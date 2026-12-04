const fs = require('node:fs');
const path = require('node:path');

const [modulePath, outputPath] = process.argv.slice(2);
if (!modulePath || !outputPath) throw new Error('Pass the lunar-javascript module path and output TSV path.');
const { LunarYear, Solar } = require(path.resolve(modulePath));
const months = new Map();
for (let year = 1901; year <= 2101; year++) {
    for (const month of LunarYear.fromYear(year).getMonths()) {
        const date = Solar.fromJulianDay(month.getFirstJulianDay()).toYmd();
        const values = [month.getYear(), month.getMonth()].join('\t');
        const previous = months.get(date);
        if (previous !== undefined && previous !== values) throw new Error(`Conflicting lunar month data on ${date}`);
        months.set(date, values);
    }
}
const rows = ['# lunar-javascript 1.7.7 · 农历月首的公历日期、农历年、农历月（负数表示闰月）'];
for (const date of [...months.keys()].sort()) rows.push(`${date}\t${months.get(date)}`);
fs.mkdirSync(path.dirname(outputPath), {recursive: true});
fs.writeFileSync(outputPath, rows.join('\n') + '\n');
