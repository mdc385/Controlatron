"""Rebuild the bundled Noto Sans SC subsets for the Chinese UI.

The app embeds two static Noto Sans SC subsets (Regular 400 and Bold 700) that
cover every non-ASCII character used in app/controlatron/src/*.rs plus ASCII and
common CJK punctuation. Run this script after adding new Chinese text:

    python tools/update-cjk-fonts.py

Requires Python with fonttools (pip install fonttools) and internet access to
download the Noto Sans SC variable font (SIL OFL 1.1) once into the temp folder.
"""
import glob
import os
import tempfile
import urllib.request

from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "controlatron", "src")
OUTDIR = os.path.join(ROOT, "res", "font")
FONT_URL = "https://raw.githubusercontent.com/google/fonts/main/ofl/notosanssc/NotoSansSC%5Bwght%5D.ttf"


def main():
    tmp = tempfile.gettempdir()
    var_path = os.path.join(tmp, "NotoSansSC-var.ttf")
    if not os.path.exists(var_path):
        print("downloading Noto Sans SC variable font...")
        urllib.request.urlretrieve(FONT_URL, var_path)

    chars = set(chr(c) for c in range(0x20, 0x7F))
    for path in glob.glob(os.path.join(SRC, "*.rs")):
        with open(path, encoding="utf-8") as f:
            for ch in f.read():
                if ord(ch) > 0x7F:
                    chars.add(ch)
    for ch in "，。、；：！？（）【】《》“”‘’—…·°•":
        chars.add(ch)
    unicodes = sorted(ord(c) for c in chars)
    print("non-ascii chars:", len([c for c in chars if ord(c) > 0x7F]))

    for weight, name in ((400, "notosanssc_regular.ttf"), (700, "notosanssc_bold.ttf")):
        font = TTFont(var_path)
        inst = instantiateVariableFont(font, {"wght": weight})
        tmp_font = os.path.join(tmp, "noto_sc_%d.ttf" % weight)
        inst.save(tmp_font)
        out = os.path.join(OUTDIR, name)
        subset.main([
            tmp_font,
            "--output-file=" + out,
            "--layout-features=*",
            "--no-hinting",
            "--name-IDs=*",
            "--unicodes=" + ",".join("U+%04X" % u for u in unicodes),
        ])
        os.remove(tmp_font)
        print("wrote", name, os.path.getsize(out))


if __name__ == "__main__":
    main()
