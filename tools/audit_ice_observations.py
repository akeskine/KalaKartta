"""Inventory all historical SYKE ice observations; write coverage, not raw measurements."""
import concurrent.futures
import json
import sys
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path
import time
import urllib.parse
import urllib.request

BASE = 'https://rajapinnat.ymparisto.fi/api/Hydrologiarajapinta/1.2/odata/'
ROOT = Path(__file__).resolve().parents[1]
PAGE_SIZE = 500


def fetch(table, **query):
    url = BASE + table + '?' + urllib.parse.urlencode({'$' + k: v for k, v in query.items()})
    for attempt in range(3):
        try:
            request = urllib.request.Request(url, headers={'Accept': 'application/json'})
            with urllib.request.urlopen(request, timeout=60) as response:
                return json.load(response)
        except Exception as error:
            if attempt == 2:
                if hasattr(error, 'read'):
                    print(error.read().decode('utf-8', 'replace')[:3000], flush=True)
                raise
            time.sleep(attempt + 1)


def main():
    places = fetch('Paikka', filter='Suure_Id eq 9', top=1000)
    assert not places.get('odata.nextLink'), 'Station inventory was truncated'
    stations = {row['Paikka_Id']: row for row in places['value']}
    flags = {row['Lippu_id']: row for row in fetch('Lippu')['value']}
    count = int(fetch('Jaanpaksuus', inlinecount='allpages', top=0)['odata.count'])
    coverage = defaultdict(dict)
    rows_seen = 0
    negative = Counter()

    def page(skip):
        result = fetch('Jaanpaksuus', select='Paikka_Id,Aika,Lippu_Id,Arvo',
                       orderby='Paikka_Id,Aika,Lippu_Id', skip=skip, top=PAGE_SIZE)
        rows = result['value']
        assert len(rows) == min(PAGE_SIZE, count - skip), (skip, len(rows))
        return rows

    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        for page_index, rows in enumerate(pool.map(page, range(0, count, PAGE_SIZE))):
            rows_seen += len(rows)
            for row in rows:
                station_id, flag, value = row['Paikka_Id'], row['Lippu_Id'], row['Arvo']
                info = coverage[station_id].setdefault(flag, {'rows': 0, 'values': 0, 'first': row['Aika'], 'last': row['Aika']})
                info['rows'] += 1
                info['values'] += value is not None
                info['first'] = min(info['first'], row['Aika'])
                info['last'] = max(info['last'], row['Aika'])
                if value is not None and value < 0:
                    negative[flag] += 1
            if page_index % 20 == 0:
                print(f'{rows_seen}/{count} rows', flush=True)
    assert rows_seen == count
    for station_id in coverage:
        if station_id not in stations:
            stations[station_id] = fetch(f'Paikka({station_id})')
    summary = []
    for flag in sorted({flag for series in coverage.values() for flag in series}):
        available = [series[flag] for series in coverage.values() if flag in series]
        summary.append({'flag': flag, 'name': flags[flag]['LippuKoodi'], 'description': flags[flag]['Kuvaus'],
                        'stations': sum(info['values'] > 0 for info in available),
                        'rows': sum(info['rows'] for info in available),
                        'values': sum(info['values'] for info in available), 'negative_values': negative[flag]})
    report = {'retrieved_at': datetime.now(timezone.utc).isoformat(), 'source': BASE,
              'rows': rows_seen, 'registered_stations': len(stations), 'stations_with_rows': len(coverage),
              'measurement_types': summary,
              'stations': [{'id': sid, 'name': place['Nimi'].strip(), 'municipality': place['KuntaNimi'],
                            'status_id': place['Tila_Id'], 'measurements': coverage[sid]}
                           for sid, place in sorted(stations.items())]}
    (ROOT / 'docs/jaahavaintojen-saatavuus.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    lines = ['# Syken jäähavaintojen saatavuus', '', f"Haettu {report['retrieved_at']}. Lähde: {BASE}", '',
             f"Koko Jaanpaksuus-taulu: {rows_seen} riviä, {len(coverage)} asemaa, myös lopetetut havaintosarjat.", '',
             '| Tunnus | Mittaus | Asemia, joilla arvoja | Arvoja |', '|---|---|---:|---:|']
    lines += [f"| {r['flag']} | {r['name']} | {r['stations']} | {r['values']} |" for r in summary]
    lines += ['', 'Asemien mittaustyypit kattavat koko saatavilla olevan historian. Sarakkeen puuttuminen ei tarkoita nollaa.', '',
              '| Asema | Kunta | Mittaustyyppien tunnukset |', '|---|---|---|']
    for row in report['stations']:
        available = ', '.join(str(flag) for flag, info in sorted(row['measurements'].items()) if info['values']) or 'Ei havaintoja'
        lines.append(f"| {row['name']} ({row['id']}) | {row['municipality']} | {available} |")
    (ROOT / 'docs/jaahavaintojen-saatavuus.md').write_text('\n'.join(lines) + '\n', encoding='utf-8')
    print(json.dumps({k: v for k, v in report.items() if k != 'stations'}, ensure_ascii=True), flush=True)


def check_recent():
    now = datetime.now(timezone.utc)
    try:
        cutoff = now.replace(year=now.year - 2)
    except ValueError:
        cutoff = now.replace(year=now.year - 2, day=28)
    dates = f"Aika gt datetime'{cutoff.strftime('%Y-%m-%dT%H:%M:%S')}' and Aika le datetime'{now.strftime('%Y-%m-%dT%H:%M:%S')}' and Arvo ne null"
    latest = {}
    requests = 0
    def batch(ids=None):
        nonlocal requests
        station_filter = '' if ids is None else ' and (' + ' or '.join(f'Paikka_Id eq {sid}' for sid in ids) + ')'
        rows = fetch('Jaanpaksuus', filter=dates + station_filter, select='Paikka_Id,Aika', orderby='Aika desc', top=500)['value']
        requests += 1
        for row in rows:
            sid = row['Paikka_Id']
            latest[sid] = max(latest.get(sid, ''), row['Aika'])
        return len(rows)
    if batch() == 500:
        stations = fetch('Paikka', filter='Suure_Id eq 9', select='Paikka_Id', top=500)['value']
        remaining = [row['Paikka_Id'] for row in stations if row['Paikka_Id'] not in latest]
        for offset in range(0, len(remaining), 10):
            pending = remaining[offset:offset + 10]
            while pending:
                if batch(pending) < 500:
                    break
                next_ids = [sid for sid in pending if sid not in latest]
                assert len(next_ids) < len(pending)
                pending = next_ids
    report = json.loads((ROOT / 'docs/jaahavaintojen-saatavuus.json').read_text(encoding='utf-8'))
    expected = {row['id'] for row in report['stations'] if any(
        cutoff < datetime.fromisoformat(info['last']).replace(tzinfo=timezone.utc) <= now
        for info in row['measurements'].values())}
    assert set(latest) == expected, {'only_recent_query': list(set(latest) - expected), 'only_full_audit': list(expected - set(latest))}
    print(json.dumps({'recent_stations': len(latest), 'requests': requests, 'matches_full_historical_audit': True}))


def check_flow():
    now = datetime.now(timezone.utc)
    try:
        cutoff = now.replace(year=now.year - 2)
    except ValueError:
        cutoff = now.replace(year=now.year - 2, day=28)
    stations = []
    while True:
        rows = fetch('Paikka', filter='Suure_Id eq 2', orderby='Paikka_Id', skip=len(stations), top=500)['value']
        stations.extend(rows)
        if len(rows) < 500:
            break
    latest = {}
    requests = 0

    def batch(ids=None):
        nonlocal requests
        condition = '' if ids is None else ' and (' + ' or '.join(f'Paikka_Id eq {sid}' for sid in ids) + ')'
        dates = f"Aika gt datetime'{cutoff.strftime('%Y-%m-%dT%H:%M:%S')}' and Aika le datetime'{now.strftime('%Y-%m-%dT%H:%M:%S')}' and Arvo ne null"
        rows = fetch('Virtaama', filter=dates + condition, select='Paikka_Id,Aika', orderby='Aika desc', top=500)['value']
        requests += 1
        for row in rows:
            sid = row['Paikka_Id']
            latest[sid] = max(latest.get(sid, ''), row['Aika'])
        return len(rows)
    if batch() == 500:
        remaining = [row['Paikka_Id'] for row in stations if row['Paikka_Id'] not in latest]
        for offset in range(0, len(remaining), 10):
            pending = remaining[offset:offset + 10]
            while pending:
                if batch(pending) < 500:
                    break
                next_ids = [sid for sid in pending if sid not in latest]
                assert len(next_ids) < len(pending)
                pending = next_ids
    sid = next(iter(latest))
    first = fetch('Virtaama', filter=f'Paikka_Id eq {sid}', orderby='Aika desc', top=11)['value']
    before = first[9]['Aika']
    older = fetch('Virtaama', filter=f"Paikka_Id eq {sid} and Aika lt datetime'{before}'", orderby='Aika desc', top=91)['value']
    assert all(row['Aika'] < before for row in older)
    assert all(float(row['Arvo']) == float(row['Arvo']) for row in first if row['Arvo'] is not None)
    print(json.dumps({'registered_flow_stations': len(stations), 'recent_flow_stations': len(latest),
                      'recency_requests': requests, 'sample_station': sid, 'sample_latest': first[0],
                      'older_page_rows': len(older)}, ensure_ascii=True))


if __name__ == '__main__':
    if '--check-flow' in sys.argv:
        check_flow()
    elif '--check-recent' in sys.argv:
        check_recent()
    else:
        main()
