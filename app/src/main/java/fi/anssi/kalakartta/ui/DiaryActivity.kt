package fi.anssi.kalakartta.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.StyleSpan
import android.graphics.Rect
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.lifecycleScope
import fi.anssi.kalakartta.R
import fi.anssi.kalakartta.data.AppDatabase
import fi.anssi.kalakartta.data.FishDiaryPage
import fi.anssi.kalakartta.data.FishDiarySearchDictionary
import fi.anssi.kalakartta.data.Media
import fi.anssi.kalakartta.utils.FishDiaryPageSearchQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs

class DiaryActivity : AppCompatActivity() {
    private lateinit var db: AppDatabase
    private lateinit var calendarGrid: GridLayout
    private lateinit var monthYearSelector: MonthYearSelector
    private lateinit var diaryPagesContainer: LinearLayout
    private lateinit var noPagesText: TextView
    private lateinit var calendarNavigation: FrameLayout
    private lateinit var diaryPagesDivider: View
    private lateinit var diaryScrollView: ScrollView
    private lateinit var searchEdit: EditText
    private lateinit var searchButton: Button
    private lateinit var clearSearchButton: Button
    private lateinit var searchResultCountText: TextView
    private lateinit var searchProgress: ProgressBar
    private lateinit var searchResultsRecyclerView: LinearLayout
    private lateinit var loadMoreSearchButton: Button
    private lateinit var generateMissingDaysButton: TextView
    private var isGeneratingMissingDays = false
    private var diaryLoadRequestId = 0L
    private var allDiaryPages: List<FishDiaryPage> = emptyList()
    private var currentCalendar = Calendar.getInstance(TimeZone.getTimeZone("Europe/Helsinki"))
    private var selectedCalendar = Calendar.getInstance(TimeZone.getTimeZone("Europe/Helsinki"))
    private val timeZone = TimeZone.getTimeZone("Europe/Helsinki")
    private var searchQuery = ""
    private var searchOffset = 0
    private var searchTotalCount = 0
    private var searchRequestId = 0L
    private var isSearchMode = false
    private val searchResultPages = mutableListOf<FishDiaryPage>()
    private var diarySwipe: DiarySwipe? = null
    private var diaryListRequestId = 0L

    private data class DiarySwipe(
        val item: View,
        val x: Float,
        val y: Float,
        var captured: Boolean = false,
        var cancelled: Boolean = false
    )

    private data class SwipeDestination(val pageId: Long, val chronologicalStep: Int)

    companion object {
        private const val EDIT_PAGE_REQUEST = 2001
        private const val SEARCH_QUERY_STATE = "diary_search_query"
        private const val SEARCH_PAGE_SIZE = 50
    }

    private val editPageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) loadDiaryPages()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        lockToCurrentOrientation()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") { window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON) }
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_diary)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        diaryScrollView = findViewById(R.id.diaryScrollView)
        val baseBottomPadding = (24 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(diaryScrollView) { view, insets ->
            val navigationBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, baseBottomPadding + navigationBottom)
            insets
        }
        ViewCompat.requestApplyInsets(diaryScrollView)
        db = AppDatabase.getInstance(this)
        calendarGrid = findViewById(R.id.calendarGrid)
        diaryPagesContainer = findViewById(R.id.diaryPagesContainer)
        noPagesText = findViewById(R.id.noPagesText)
        calendarNavigation = findViewById(R.id.calendarNavigation)
        monthYearSelector = MonthYearSelector(
            this, 1..9999, currentCalendar.get(Calendar.YEAR), currentCalendar.get(Calendar.MONTH)
        ).apply { onMonthChanged = { year, month -> navigateToMonth(year, month) } }
        calendarNavigation.addView(monthYearSelector, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
        ))
        diaryPagesDivider = findViewById(R.id.diaryPagesDivider)
        searchEdit = findViewById(R.id.diarySearchEdit)
        searchButton = findViewById(R.id.diarySearchButton)
        clearSearchButton = findViewById(R.id.clearDiarySearchButton)
        searchResultCountText = findViewById(R.id.searchResultCountText)
        searchProgress = findViewById(R.id.searchProgress)
        searchResultsRecyclerView = findViewById(R.id.searchResultsRecyclerView)
        loadMoreSearchButton = findViewById(R.id.loadMoreSearchButton)
        findViewById<View>(R.id.backButton).setOnClickListener { finishToSettings() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishToMap()
            }
        })
        findViewById<View>(R.id.addDiaryPageButton).setOnClickListener { openNewPage() }
        generateMissingDaysButton = findViewById(R.id.generateMissingDaysButton)
        generateMissingDaysButton.setOnClickListener { generateMissingDays() }
        searchButton.setOnClickListener { performSearch(searchEdit.text.toString()) }
        clearSearchButton.setOnClickListener { searchEdit.text.clear() }
        searchEdit.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch(searchEdit.text.toString())
                true
            } else {
                false
            }
        }
        searchEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                clearSearchButton.visibility = if (s.isNullOrBlank()) View.GONE else View.VISIBLE
                if (isSearchMode && s.isNullOrBlank()) clearSearchMode()
            }
        })
        loadMoreSearchButton.setOnClickListener { loadMoreSearchResults() }

        val restoredSearchQuery = savedInstanceState?.getString(SEARCH_QUERY_STATE).orEmpty()
        loadDiaryPages()
        if (restoredSearchQuery.isNotBlank()) {
            searchEdit.setText(restoredSearchQuery)
            performSearch(restoredSearchQuery)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!::diaryPagesContainer.isInitialized || !::searchResultsRecyclerView.isInitialized) return
        for (container in listOf(diaryPagesContainer, searchResultsRecyclerView)) {
            for (index in 0 until container.childCount) {
                val button = container.getChildAt(index).findViewById<View>(R.id.diaryPageMapButton)
                val page = button.tag as? FishDiaryPage ?: continue
                updateMapButtonVisibility(button, page)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(SEARCH_QUERY_STATE, if (isSearchMode) searchQuery else "")
        super.onSaveInstanceState(outState)
    }

    private fun loadDiaryPages() {
        val requestId = ++diaryLoadRequestId
        if (isSearchMode) performSearch(searchQuery)
        lifecycleScope.launch {
            val (pages, hasMissingDays) = withContext(Dispatchers.IO) {
                val pages = db.fishDiaryPageDao().getAll()
                    .sortedWith(compareBy<FishDiaryPage> { it.startDate }.thenBy { it.id })
                val missing = DiaryPageGenerator.missingDays(db.fishingSessionDao().getAll(), pages)
                pages to missing.isNotEmpty()
            }
            if (requestId != diaryLoadRequestId) return@launch
            allDiaryPages = pages
            generateMissingDaysButton.visibility = if (hasMissingDays) View.VISIBLE else View.GONE
            if (!isSearchMode) selectDate(selectedCalendar)
        }
    }

    private fun generateMissingDays(fromFishPoints: Boolean = false) {
        if (isGeneratingMissingDays) return
        isGeneratingMissingDays = true
        diaryLoadRequestId++
        generateMissingDaysButton.isEnabled = false
        generateMissingDaysButton.setText(R.string.diary_generating_missing_days)
        lifecycleScope.launch {
            try {
                val (days, orphanDays) = withContext(Dispatchers.IO) {
                    val days = if (fromFishPoints) {
                        DiaryPageGenerator.generateMissingCatchPages(db)
                    } else {
                        DiaryPageGenerator.generateMissingPages(db)
                    }
                    val orphanDays = if (fromFishPoints) emptyList() else {
                        DiaryPageGenerator.missingCatchDays(db.fishCatchDao().getAll(), db.fishDiaryPageDao().getAll())
                    }
                    days to orphanDays
                }
                generateMissingDaysButton.visibility = View.GONE
                loadDiaryPages()
                AlertDialog.Builder(this@DiaryActivity)
                    .setMessage(generationMessage(days))
                    .setCancelable(false)
                    .setPositiveButton("OK") { _, _ ->
                        if (orphanDays.isNotEmpty()) confirmCatchPageGeneration(orphanDays)
                    }
                    .show()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Toast.makeText(this@DiaryActivity, R.string.diary_generation_failed, Toast.LENGTH_LONG).show()
            } finally {
                isGeneratingMissingDays = false
                generateMissingDaysButton.isEnabled = true
                generateMissingDaysButton.setText(R.string.diary_generate_missing_days)
            }
        }
    }

    private fun generationMessage(days: List<Long>): String {
        if (days.isEmpty()) return getString(R.string.diary_generated_no_days)
        return getString(
            R.string.diary_generated_days, days.size,
            formatGenerationDate(days.first()), formatGenerationDate(days.last())
        )
    }

    private fun confirmCatchPageGeneration(days: List<Long>) {
        val dialog = AlertDialog.Builder(this)
            .setMessage(getString(
                R.string.diary_generate_catch_days_confirmation, days.size,
                formatGenerationDate(days.first()), formatGenerationDate(days.last())
            ))
            .setPositiveButton("Kyllä") { _, _ -> generateMissingDays(fromFishPoints = true) }
            .setNegativeButton("Ei", null)
            .show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).apply {
            isFocusableInTouchMode = true
            requestFocus()
        }
    }

    private fun formatGenerationDate(day: Long): String =
        SimpleDateFormat("dd.MM.yyyy", Locale("fi", "FI")).apply {
            timeZone = this@DiaryActivity.timeZone
        }.format(Date(day))

    private fun performSearch(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            clearSearchMode()
            return
        }

        searchQuery = query
        searchOffset = 0
        searchTotalCount = 0
        searchRequestId++
        isSearchMode = true
        searchResultPages.clear()
        searchResultsRecyclerView.removeAllViews()
        setSearchModeViews(true)
        searchProgress.visibility = View.VISIBLE
        searchResultCountText.text = "Haetaan..."
        loadSearchPage(append = false, requestId = searchRequestId)
    }

    private fun clearSearchMode(date: Calendar = selectedCalendar, destination: SwipeDestination? = null) {
        searchRequestId++
        searchQuery = ""
        searchOffset = 0
        searchTotalCount = 0
        isSearchMode = false
        searchResultPages.clear()
        searchResultsRecyclerView.removeAllViews()
        setSearchModeViews(false)
        selectDate(date, destination)
    }

    private fun setSearchModeViews(searchMode: Boolean) {
        calendarNavigation.visibility = if (searchMode) View.GONE else View.VISIBLE
        calendarGrid.visibility = if (searchMode) View.GONE else View.VISIBLE
        diaryPagesDivider.visibility = if (searchMode) View.GONE else View.VISIBLE
        diaryScrollView.visibility = View.VISIBLE
        diaryPagesContainer.visibility = if (searchMode) View.GONE else View.VISIBLE
        searchResultsRecyclerView.visibility = if (searchMode) View.VISIBLE else View.GONE
        loadMoreSearchButton.visibility = View.GONE
        searchResultCountText.visibility = if (searchMode) View.VISIBLE else View.GONE
        searchProgress.visibility = View.GONE
        noPagesText.visibility = View.GONE
        if (!searchMode) noPagesText.text = "Ei päiväkirjasivuja tälle päivälle."
    }

    private fun loadMoreSearchResults() {
        if (!isSearchMode || searchProgress.visibility == View.VISIBLE || searchOffset >= searchTotalCount) return
        searchRequestId++
        loadSearchPage(append = true, requestId = searchRequestId)
    }

    private fun loadSearchPage(append: Boolean, requestId: Long) {
        val querySnapshot = searchQuery
        val offset = if (append) searchOffset else 0
        searchProgress.visibility = View.VISIBLE
        loadMoreSearchButton.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val dictionary = FishDiarySearchDictionary.load(this@DiaryActivity)
                    val criteria = FishDiaryPageSearchQuery.parse(querySnapshot, dictionary)
                    val dao = db.fishDiaryPageDao()
                    val totalCount = if (append) null else dao.count(FishDiaryPageSearchQuery.countQuery(criteria))
                    val pages = dao.search(FishDiaryPageSearchQuery.searchQuery(criteria, SEARCH_PAGE_SIZE, offset))
                    SearchPageResult(totalCount, pages)
                }

                if (requestId != searchRequestId || !isSearchMode || querySnapshot != searchQuery) return@launch
                if (!append) {
                    searchResultsRecyclerView.removeAllViews()
                    searchResultPages.clear()
                }
                searchResultPages += result.pages
                result.pages.forEach { page -> addSearchResultItem(page) }
                updateSearchResultTitles()
                result.totalCount?.let { searchTotalCount = it }
                searchOffset += result.pages.size
                searchProgress.visibility = View.GONE
                searchResultCountText.text = "$searchTotalCount hakutulosta"
                noPagesText.text = "Hakusanalla ei löytynyt päiväkirjasivuja."
                noPagesText.visibility = if (searchOffset == 0) View.VISIBLE else View.GONE
                val hasMorePages = result.pages.size == SEARCH_PAGE_SIZE && searchOffset < searchTotalCount
                loadMoreSearchButton.visibility = if (hasMorePages) View.VISIBLE else View.GONE
            } catch (_: Exception) {
                if (requestId != searchRequestId || !isSearchMode || querySnapshot != searchQuery) return@launch
                searchProgress.visibility = View.GONE
                searchResultCountText.text = "Haun suorittaminen epäonnistui."
                noPagesText.text = "Hakua ei voitu suorittaa."
                noPagesText.visibility = View.VISIBLE
            }
        }
    }

    private data class SearchPageResult(
        val totalCount: Int?,
        val pages: List<FishDiaryPage>
    )

    private fun navigateToMonth(year: Int, month: Int) {
        val day = selectedCalendar.get(Calendar.DAY_OF_MONTH)
        val target = selectedCalendar.clone() as Calendar
        target.set(Calendar.DAY_OF_MONTH, 1); target.set(Calendar.YEAR, year); target.set(Calendar.MONTH, month)
        target.set(Calendar.DAY_OF_MONTH, minOf(day, target.getActualMaximum(Calendar.DAY_OF_MONTH)))
        selectDate(target)
    }

    private fun selectDate(cal: Calendar, destination: SwipeDestination? = null) {
        selectedCalendar = normalizeCalendar(cal.clone() as Calendar)
        currentCalendar = (selectedCalendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }
        updateCalendar()
        updateDiaryPageList(destination)
    }

    private fun updateDiaryPageList(destination: SwipeDestination?) {
        val requestId = ++diaryListRequestId
        val selectedDate = selectedCalendar.clone() as Calendar
        val pages = allDiaryPages.filter { pageCoversDate(it, selectedDate) }
        diaryPagesContainer.removeAllViews()
        noPagesText.visibility = View.GONE
        lifecycleScope.launch {
            val media = withContext(Dispatchers.IO) { mediaForDate(selectedDate) }
            if (requestId != diaryListRequestId || isSearchMode || isFinishing) return@launch
            noPagesText.visibility = if (pages.isEmpty()) View.VISIBLE else View.GONE
            pages.forEachIndexed { index, page ->
                val pageNumber = if (pages.size > 1) index + 1 else null
                val item = addDiaryPageItem(page, pageNumber, media)
                if (destination != null && page.id == destination.pageId) {
                    showSwipedPage(item, destination.chronologicalStep)
                }
            }
        }
    }

    private fun addDiaryPageItem(page: FishDiaryPage, pageNumber: Int?, media: List<Media>): View {
        val item = LayoutInflater.from(this).inflate(R.layout.item_diary_page, diaryPagesContainer, false)
        val details = item.findViewById<TextView>(R.id.diaryPageDetails)
        val mediaLayout = item.findViewById<LinearLayout>(R.id.mediaListLayout)
        item.tag = page.id
        item.findViewById<TextView>(R.id.diaryPageTitle).text = formatPageTitle(page, pageNumber)
        bindPageContent(item, page)
        DiaryMediaGallery.render(this, mediaLayout, media)
        setPageExpanded(item, false)
        item.setOnClickListener { setPageExpanded(item, details.visibility != View.VISIBLE) }
        item.findViewById<ImageView>(R.id.editDiaryPageButton).setOnClickListener { showPageMenu(it, page) }
        diaryPagesContainer.addView(item)
        return item
    }

    private fun setPageExpanded(item: View, expanded: Boolean) {
        val visibility = if (expanded) View.VISIBLE else View.GONE
        item.findViewById<View>(R.id.diaryPageDetails).visibility = visibility
        item.findViewById<View>(R.id.diaryPageStory).visibility = visibility
        item.findViewById<View>(R.id.expandDiaryPageIcon).rotation = if (expanded) 180f else 0f
        val mediaLayout = item.findViewById<LinearLayout>(R.id.mediaListLayout)
        mediaLayout.visibility = if (mediaLayout.childCount > 0) visibility else View.GONE
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (!::diaryPagesContainer.isInitialized) return super.dispatchTouchEvent(event)

        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val item = expandedPageAt(event.rawX, event.rawY)
            diarySwipe = item?.let { DiarySwipe(it, event.x, event.y) }
        }

        val swipe = diarySwipe ?: return super.dispatchTouchEvent(event)
        val dx = event.x - swipe.x
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!swipe.captured) {
                    val dy = event.y - swipe.y
                    val slop = ViewConfiguration.get(this).scaledTouchSlop
                    if (abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) {
                        swipe.captured = true
                        swipe.item.animate().cancel()
                        swipe.item.alpha = 1f
                        val cancel = MotionEvent.obtain(event)
                        cancel.action = MotionEvent.ACTION_CANCEL
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                    } else if (abs(dy) > slop) {
                        diarySwipe = null
                    }
                }
                if (swipe.captured && !swipe.cancelled) {
                    val maxOffset = swipe.item.width * 0.3f
                    swipe.item.translationX = (dx * 0.75f).coerceIn(-maxOffset, maxOffset)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                swipe.cancelled = true
                if (swipe.captured) resetSwipedPage(swipe.item) else diarySwipe = null
            }
            MotionEvent.ACTION_CANCEL -> {
                diarySwipe = null
                if (swipe.captured) resetSwipedPage(swipe.item)
            }
            MotionEvent.ACTION_UP -> {
                diarySwipe = null
                val minDistance = 56 * resources.displayMetrics.density
                if (swipe.captured && !swipe.cancelled) {
                    val step = if (dx < 0) 1 else -1
                    val opened = abs(dx) >= minDistance && abs(dx) > abs(event.y - swipe.y) * 1.5f &&
                        openAdjacentPage(swipe.item, step)
                    if (!opened) resetSwipedPage(swipe.item)
                }
            }
        }
        return swipe.captured || super.dispatchTouchEvent(event)
    }

    private fun resetSwipedPage(item: View) {
        item.animate().translationX(0f).setDuration(160L).start()
    }

    private fun expandedPageAt(rawX: Float, rawY: Float): View? {
        val container = if (isSearchMode) searchResultsRecyclerView else diaryPagesContainer
        val location = IntArray(2)
        val bounds = Rect()
        for (index in 0 until container.childCount) {
            val item = container.getChildAt(index)
            if (item.findViewById<View>(R.id.diaryPageDetails).visibility != View.VISIBLE ||
                !item.getLocalVisibleRect(bounds)
            ) continue
            item.getLocationOnScreen(location)
            if (bounds.contains((rawX - location[0]).toInt(), (rawY - location[1]).toInt())) return item
        }
        return null
    }

    private fun openAdjacentPage(source: View, step: Int): Boolean {
        val container = if (isSearchMode) searchResultsRecyclerView else diaryPagesContainer
        if (source.parent != container ||
            source.findViewById<View>(R.id.diaryPageDetails).visibility != View.VISIBLE
        ) return false
        val index = allDiaryPages.indexOfFirst { it.id == source.tag }
        if (index == -1) return false
        val target = allDiaryPages.getOrNull(index + step) ?: return false
        val destination = SwipeDestination(target.id, step)
        val targetDate = if (pageCoversDate(target, selectedCalendar)) {
            selectedCalendar
        } else {
            Calendar.getInstance(timeZone).apply { timeInMillis = target.startDate }
        }
        if (isSearchMode) {
            clearSearchMode(targetDate, destination)
            searchEdit.text.clear()
            searchEdit.clearFocus()
        } else if (isSameDay(targetDate, selectedCalendar)) {
            val item = diaryPagesContainer.findViewWithTag<View>(target.id) ?: return false
            source.translationX = 0f
            setPageExpanded(source, false)
            showSwipedPage(item, step)
        } else {
            selectDate(targetDate, destination)
        }
        return true
    }

    private fun showSwipedPage(item: View, step: Int) {
        setPageExpanded(item, true)
        diaryScrollView.doOnPreDraw {
            if (!isSearchMode && item.parent == diaryPagesContainer &&
                item.findViewById<View>(R.id.diaryPageDetails).visibility == View.VISIBLE
            ) {
                val visibleHeight = diaryScrollView.height - diaryScrollView.paddingTop - diaryScrollView.paddingBottom
                val bounds = Rect(0, 0, item.width, minOf(item.height, visibleHeight))
                item.requestRectangleOnScreen(bounds, true)
                item.translationX = step * 40f * resources.displayMetrics.density
                item.alpha = 0.75f
                item.animate().translationX(0f).alpha(1f).setDuration(180L).start()
            }
        }
    }

    private fun bindPageContent(item: View, page: FishDiaryPage) {
        item.findViewById<TextView>(R.id.diaryPageDetails).text = buildPageDetails(page)
        item.findViewById<TextView>(R.id.diaryPageStoryText).text = page.story.ifBlank { "Ei kertomusta." }
        val mapButton = item.findViewById<View>(R.id.diaryPageMapButton)
        mapButton.tag = page
        mapButton.visibility = View.INVISIBLE
        updateMapButtonVisibility(mapButton, page)
        mapButton.setOnClickListener {
            val range = DiaryPageDateRange.from(page)
            SummaryMapNavigator.open(this, db, range.start, range.end, returnToDiary = true)
        }
    }

    private fun updateMapButtonVisibility(button: View, page: FishDiaryPage) {
        val range = DiaryPageDateRange.from(page)
        lifecycleScope.launch {
            val hasMapContent = withContext(Dispatchers.IO) {
                db.fishingSessionDao().hasSessionInRange(range.start, range.end) ||
                    db.fishCatchDao().hasFishPointsInRange(range.start, range.end)
            }
            button.visibility = if (hasMapContent) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun buildPageDetails(page: FishDiaryPage): CharSequence {
        val dates = formatPageDates(page)
        val result = SpannableStringBuilder()
        appendBoldLine(result, "Päivä: ", dates)
        appendBoldLine(result, "Paikka: ", page.location.ifBlank { "-" })
        appendBoldLine(result, "Kalastustapa: ", page.fishingMethod.ifBlank { "-" })
        appendBoldLine(result, "Saalis: ", page.catch.ifBlank { "-" })
        return result.trimEnd()
    }

    private fun mediaForDate(date: Calendar): List<Media> {
        val start = normalizeCalendar(date.clone() as Calendar)
        val end = start.clone() as Calendar
        end.add(Calendar.DAY_OF_MONTH, 1)
        return db.mediaDao().getMediaForDate(start.timeInMillis, end.timeInMillis)
    }

    private fun appendBoldLine(result: SpannableStringBuilder, label: String, value: String) {
        val start = result.length
        result.append(label)
        result.setSpan(StyleSpan(Typeface.BOLD), start, result.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        result.append(value).append("\n")
    }

    private fun showPageMenu(anchor: View, page: FishDiaryPage) {
        PopupMenu(this, anchor).apply {
            menu.add("Muokkaa"); menu.add("Poista")
            setOnMenuItemClickListener { when (it.title) {
                "Muokkaa" -> { openEditPage(page.id); true }
                "Poista" -> { confirmDelete(page); true }
                else -> false
            } }
            show()
        }
    }

    private fun confirmDelete(page: FishDiaryPage) {
        AlertDialog.Builder(this).setTitle("Poistetaanko päiväkirjasivu?")
            .setMessage("Haluatko varmasti poistaa tämän päiväkirjasivun?")
            .setPositiveButton("Poista") { _, _ -> lifecycleScope.launch {
                withContext(Dispatchers.IO) { db.fishDiaryPageDao().delete(page) }
                loadDiaryPages()
            } }.setNegativeButton("Peruuta", null).show()
    }

    private fun openNewPage() {
        editPageLauncher.launch(Intent(this, EditDiaryPageActivity::class.java).putExtra(EditDiaryPageActivity.EXTRA_START_DATE, selectedCalendar.timeInMillis))
    }

    private fun openEditPage(id: Long) {
        editPageLauncher.launch(Intent(this, EditDiaryPageActivity::class.java).putExtra(EditDiaryPageActivity.EXTRA_PAGE_ID, id))
    }

    private fun finishToSettings() {
        setResult(RESULT_OK, Intent().putExtra("BACK_TO_SETTINGS", true))
        finish()
    }

    private fun finishToMap() {
        setResult(RESULT_OK)
        finish()
    }

    private fun updateCalendar() {
        calendarGrid.removeAllViews()
        monthYearSelector.setMonth(currentCalendar.get(Calendar.YEAR), currentCalendar.get(Calendar.MONTH))
        val cal = currentCalendar.clone() as Calendar; cal.set(Calendar.DAY_OF_MONTH, 1)
        var first = cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY; if (first < 0) first += 7
        listOf("ma", "ti", "ke", "to", "pe", "la", "su").forEach { name ->
            calendarGrid.addView(TextView(this).apply { text = name; gravity = android.view.Gravity.CENTER; setPadding(0, 10, 0, 10); textSize = 12f }, GridLayout.LayoutParams().apply { width = 0; height = GridLayout.LayoutParams.WRAP_CONTENT; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
        }
        repeat(first) { calendarGrid.addView(View(this), GridLayout.LayoutParams().apply { width = 0; height = 1; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) }) }
        val inflater = LayoutInflater.from(this)
        for (day in 1..cal.getActualMaximum(Calendar.DAY_OF_MONTH)) {
            val dayView = inflater.inflate(R.layout.item_calendar_day, calendarGrid, false)
            dayView.findViewById<TextView>(R.id.dayText).text = day.toString()
            val dayCal = cal.clone() as Calendar; dayCal.set(Calendar.DAY_OF_MONTH, day)
            if (allDiaryPages.any { pageCoversDate(it, dayCal) }) dayView.findViewById<View>(R.id.sessionIndicator).visibility = View.VISIBLE
            if (isSameDay(dayCal, selectedCalendar)) { val value = android.util.TypedValue(); theme.resolveAttribute(android.R.attr.colorControlHighlight, value, true); dayView.setBackgroundColor(value.data) }
            dayView.setOnClickListener { selectDate(dayCal) }
            calendarGrid.addView(dayView, GridLayout.LayoutParams().apply { width = 0; height = GridLayout.LayoutParams.WRAP_CONTENT; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f) })
        }
    }

    private fun pageCoversDate(page: FishDiaryPage, date: Calendar): Boolean {
        val start = normalizeCalendar(Calendar.getInstance(timeZone).apply { timeInMillis = page.startDate }); val selected = normalizeCalendar(date.clone() as Calendar)
        if (page.endDate == null) return isSameDay(start, selected)
        val end = normalizeCalendar(Calendar.getInstance(timeZone).apply { timeInMillis = page.endDate })
        return !selected.before(start) && !selected.after(end)
    }

    private fun isSameDay(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun formatPageDates(page: FishDiaryPage): String {
        fun format(time: Long): String = SimpleDateFormat("d.M.yyyy", Locale("fi", "FI")).apply {
            timeZone = this@DiaryActivity.timeZone
        }.format(Date(time))
        return page.endDate?.let { "${format(page.startDate)}–${format(it)}" } ?: format(page.startDate)
    }

    private fun formatPageTitle(page: FishDiaryPage, pageNumber: Int? = null): String {
        val pageSuffix = pageNumber?.let { " (sivu $it)" }.orEmpty()
        val location = page.location.trim().ifBlank { "Ei paikkaa" }
        return "${formatPageDates(page)}$pageSuffix - $location"
    }

    private fun normalizeCalendar(cal: Calendar): Calendar {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    private fun addSearchResultItem(page: FishDiaryPage) {
        val item = LayoutInflater.from(this).inflate(
            R.layout.item_diary_page,
            searchResultsRecyclerView,
            false
        )
        val details = item.findViewById<TextView>(R.id.diaryPageDetails)
        item.tag = page.id
        item.findViewById<TextView>(R.id.diaryPageTitle).text = formatPageTitle(page)
        bindPageContent(item, page)
        setPageExpanded(item, false)
        item.setOnClickListener { setPageExpanded(item, details.visibility != View.VISIBLE) }
        item.findViewById<ImageView>(R.id.editDiaryPageButton)
            .setOnClickListener { showPageMenu(it, page) }
        searchResultsRecyclerView.addView(item)
    }

    private fun updateSearchResultTitles() {
        searchResultPages.forEachIndexed { index, page ->
            val pageNumber = searchResultPages
                .subList(0, index + 1)
                .count { isSameDiaryPageDay(it, page) }
                .let { count ->
                    if (searchResultPages.count { isSameDiaryPageDay(it, page) } > 1) count else null
                }
            searchResultsRecyclerView.getChildAt(index)
                ?.findViewById<TextView>(R.id.diaryPageTitle)
                ?.text = formatPageTitle(page, pageNumber)
        }
    }

    private fun isSameDiaryPageDay(first: FishDiaryPage, second: FishDiaryPage): Boolean {
        val firstDate = Calendar.getInstance(timeZone).apply { timeInMillis = first.startDate }
        val secondDate = Calendar.getInstance(timeZone).apply { timeInMillis = second.startDate }
        return isSameDay(firstDate, secondDate)
    }
}
