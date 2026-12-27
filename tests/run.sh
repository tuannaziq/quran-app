#!/bin/bash
# Checks that need no phone: prayer calculation, and the ACJU file's shape and known days.
set -e
cd "$(dirname "$0")/.."
o=$(mktemp -d)
javac -d "$o" app/src/main/java/com/tuannaziq/quran/Calc.java tests/CalcTest.java
java -cp "$o" com.tuannaziq.quran.CalcTest tests/calc-reference.csv
python3 - <<'P'
import json
a = json.load(open('app/src/main/assets/data/acju.json'))
assert sorted(a) == [f'{i:02d}' for i in range(1, 14)]
for z, days in a.items():
    assert len(days) == 366, z
    for d, t in days.items(): assert len(t) == 6 and t == sorted(t) and 240 < t[0] < 330 and 1050 < t[4] < 1130, (z, d, t)
assert a['01']['12-27'] == [297, 380, 733, 935, 1085, 1159]  # 4:57 6:20 12:13 3:35 6:05 7:19, published by ACJU
assert a['07']['12-27'] == [295, 378, 730, 931, 1081, 1156]
print('ACJU timetable: 13 areas, 366 days each, known days match')
P
