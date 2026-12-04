const fs = require('node:fs');
const path = require('node:path');

const [modulePath, outputPath] = process.argv.slice(2);
if (!modulePath || !outputPath) throw new Error('Pass Astronomy Engine module path and output TSV path.');
const { SearchSunLongitude } = require(path.resolve(modulePath));
const terms = Array.from({length: 24}, (_, index) => (285 + index * 15) % 360);
const rows = ['# Astronomy Engine 2.1.19 · UTC epoch seconds · 小寒至冬至，按公历年度排序'];
for (let year = 1900; year <= 2100; year++) {
    const boundaries = terms.map((longitude, index) => {
        const month = Math.floor(index / 2);
        const start = new Date(Date.UTC(year, month, index % 2 === 0 ? 0 : 14));
        const boundary = SearchSunLongitude(longitude, start, 14);
        if (!boundary) throw new Error(`No solar term found for ${year}/${month + 1}`);
        return Math.round(boundary.date.valueOf() / 1000);
    });
    rows.push([year, ...boundaries].join('\t'));
}
fs.mkdirSync(path.dirname(outputPath), {recursive: true});
fs.writeFileSync(outputPath, rows.join('\n') + '\n');
