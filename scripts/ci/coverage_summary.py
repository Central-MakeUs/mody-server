"""JaCoCo XML 리포트를 GitHub Actions 작업 요약용 마크다운 표로 바꾼다."""
import sys
import xml.etree.ElementTree as ET

LABELS = {"LINE": "라인", "BRANCH": "분기", "METHOD": "메서드", "CLASS": "클래스"}


def percent(counter):
    missed, covered = int(counter.get("missed")), int(counter.get("covered"))
    total = missed + covered
    return covered / total * 100 if total else 100.0, covered, total


def main(path):
    root = ET.parse(path).getroot()
    counters = {c.get("type"): c for c in root.findall("counter")}
    print("### 테스트 커버리지 (JaCoCo)\n")
    print("| 기준 | 커버리지 | 덮은 수 / 전체 |")
    print("| --- | ---: | ---: |")
    for key, label in LABELS.items():
        pct, covered, total = percent(counters[key])
        print(f"| {label} | {pct:.1f}% | {covered:,} / {total:,} |")


if __name__ == "__main__":
    main(sys.argv[1])
