#!/usr/bin/env python3
"""Gradle 테스트 결과 XML에서 느린 클래스와 Spring 컨텍스트 캐시 통계를 Markdown으로 요약한다.

CI 테스트 시간 병목을 찾기 위한 측정 도구다. 사용법: scripts/test-time-summary.py [결과 디렉터리] [상위 N]
컨텍스트 통계는 LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_TEST_CONTEXT_CACHE=DEBUG로 실행한 결과에만 나온다.
"""
import glob
import re
import sys
import xml.etree.ElementTree as ET

directory = sys.argv[1] if len(sys.argv) > 1 else "build/test-results/test"
top = int(sys.argv[2]) if len(sys.argv) > 2 else 25

STATS = re.compile(r"cache statistics: \[.*?size = (\d+), maxSize = (\d+).*?hitCount = (\d+), missCount = (\d+), failureCount = (\d+)")
STARTED = re.compile(r"\] (\S+)\s+: Started (\S+) in ([\d.]+) seconds")
# Duration.toString()은 60초 이상이면 PT1M5.2S, 1시간 이상이면 PT1H2M3S처럼 시·분을 붙인다.
CONTAINER = re.compile(r"Container (\S+) started in PT(?:(\d+)H)?(?:(\d+)M)?(?:([\d.]+)S)?")

suites = []
stats = None
started = []
containers = []
for path in glob.glob(f"{directory}/*.xml"):
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError:
        # 실행이 중간에 끊기면 마지막 XML이 불완전할 수 있다.
        print(f"읽지 못한 결과 파일: {path}", file=sys.stderr)
        continue
    suites.append((float(root.get("time", 0)), int(root.get("tests", 0)), root.get("name")))
    out = "".join((e.text or "") for e in root.iter("system-out"))
    for line in out.splitlines():
        m = STATS.search(line)
        if m:
            current = tuple(int(g) for g in m.groups())
            # 파일 순회 순서는 실행 순서가 아니다. 조회 횟수(적중+미스+실패)는 JVM 안에서 늘기만 하므로 가장 큰 스냅샷이 최종이다.
            if stats is None or sum(current[2:]) >= sum(stats[2:]):
                stats = current
        m = STARTED.search(line)
        if m:
            started.append((float(m.group(3)), m.group(2)))
        m = CONTAINER.search(line)
        if m and any(m.group(2, 3, 4)):
            hours, minutes, seconds = (float(g) if g else 0.0 for g in m.group(2, 3, 4))
            containers.append((hours * 3600 + minutes * 60 + seconds, m.group(1), root.get("name")))

if not suites:
    print(f"테스트 결과 XML이 없다: {directory}")
    sys.exit(0)

suites.sort(reverse=True)
total = sum(s[0] for s in suites)
print("## 테스트 시간 요약\n")
print(f"- 클래스 {len(suites)}개, 테스트 {sum(s[1] for s in suites)}건, 클래스 시간 합계 {total:.0f}초\n")
print(f"### 느린 클래스 상위 {top}개 (컨텍스트·컨테이너 기동 포함)\n")
print("| 시간(초) | 누적 % | 테스트 | 클래스 |\n|---:|---:|---:|---|")
cumulative = 0.0
for seconds, tests, name in suites[:top]:
    cumulative += seconds
    share = cumulative / total * 100 if total > 0 else 0
    print(f"| {seconds:.1f} | {share:.0f} | {tests} | {name} |")

print("\n### Spring 컨텍스트 캐시\n")
if stats is None:
    print("통계가 없다(캐시 로그 DEBUG가 꺼져 있다).")
else:
    size, max_size, hit, miss, failure = stats
    print(f"- 캐시 크기 {size}/{max_size}, 적중 {hit}, 미스(=컨텍스트 생성) {miss}, 실패 {failure}")
    if miss > max_size:
        print(f"- 미스가 최대 크기({max_size})보다 많아 밀려난 컨텍스트를 다시 만들었을 수 있다.")
print(f"- 'Started ... in N seconds' 로그 {len(started)}건, 합계 {sum(s[0] for s in started):.0f}초")
if started:
    print("\n| 기동(초) | 컨텍스트를 처음 만든 로그 이름 |\n|---:|---|")
    for seconds, name in sorted(started, reverse=True)[:10]:
        print(f"| {seconds:.1f} | {name} |")

if containers:
    print(f"\n### Testcontainers 기동\n\n- {len(containers)}개, 합계 {sum(c[0] for c in containers):.0f}초\n")
    print("| 기동(초) | 이미지 | 클래스 |\n|---:|---|---|")
    for seconds, image, name in sorted(containers, reverse=True)[:10]:
        print(f"| {seconds:.1f} | {image} | {name} |")
