import argparse
from pathlib import Path
import shutil

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont


def codepoints(project):
    characters = set(range(0x20, 0x250)) | set(range(0x2000, 0x27C0)) | set(range(0x3000, 0x3040))
    characters.update(range(0x4DC0, 0x4E00))
    characters.update(range(0xFF00, 0xFFF0))
    for lead in range(0xA1, 0xF8):
        for tail in range(0xA1, 0xFF):
            characters.update(map(ord, bytes((lead, tail)).decode("gb2312", errors="ignore")))
    for file in list(project.parent.glob("*/*.md")) + list(project.parent.glob("*/*/*.md")) + list(project.glob("app/src/main/java/**/*.java")):
        characters.update(map(ord, file.read_text(encoding="utf-8-sig")))
    return characters


def save_font(source, destination, family, characters):
    font = TTFont(source, recalcTimestamp=False)
    if "fvar" in font:
        instantiateVariableFont(font, {axis.axisTag: axis.defaultValue if axis.axisTag != "wght" else 400
                                       for axis in font["fvar"].axes}, inplace=True)
    options = subset.Options()
    options.name_IDs = [0, 1, 2, 3, 4, 6, 8, 9, 11, 13, 14, 16, 17, 18, 20, 21, 22, 25]
    fonts = subset.Subsetter(options=options)
    fonts.populate(unicodes=characters)
    fonts.subset(font)
    postscript = family.replace(" ", "") + "-Regular"
    names = {1: family, 2: "Regular", 3: postscript + ":1", 4: family + " Regular", 6: postscript,
             16: family, 17: "Regular", 18: family + " Regular", 20: postscript, 21: family, 22: "Regular", 25: postscript}
    for entry in list(font["name"].names):
        if entry.nameID in names:
            font["name"].setName(names[entry.nameID], entry.nameID, entry.platformID, entry.platEncID, entry.langID)
    cmap = font.getBestCmap()
    if len(cmap) < 6500 or not all(ord(c) in cmap for c in "六爻纳甲卦象 Markdown"):
        raise ValueError(f"Incomplete font coverage: {source}")
    font.save(destination)
    print(f"{destination.name}: {len(cmap)} characters, {destination.stat().st_size} bytes")


parser = argparse.ArgumentParser()
parser.add_argument("sources", type=Path, help="Directory containing the original font and OFL files")
args = parser.parse_args()
project = Path(__file__).resolve().parent.parent
assets = project / "app" / "src" / "main" / "assets" / "fonts"
assets.mkdir(exist_ok=True)
characters = codepoints(project)
for filename, license_name, family, output in [
    ("NotoSerifSC.ttf", "NotoSerifSC-OFL.txt", "Liuyao Serif", "LiuyaoSerif"),
    ("LXGWWenKaiLite-Regular.ttf", "LXGWWenKaiLite-OFL.txt", "Liuyao Kai", "LiuyaoKai"),
]:
    save_font(args.sources / filename, assets / f"{output}.ttf", family, characters)
    shutil.copyfile(args.sources / license_name, assets / f"{output}-OFL.txt")
