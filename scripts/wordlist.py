"""Build with wordfreq 3.1.1, msgpack and upstream NOTICE.md supplied as argv[1]."""
import gzip, msgpack, re, sys
from pathlib import Path
from importlib.util import find_spec

source=Path(find_spec("wordfreq").origin).parent/"data/large_en.msgpack.gz"
with gzip.open(source) as src:
    buckets=msgpack.unpack(src)
assert buckets[0]["format"]=="cB"
path=Path("app/src/main/assets/english.txt")
with path.open("w") as out:
    print("# SteadyTouch English word frequencies. Derived from wordfreq 3.1.1 by Robyn Speer.",file=out)
    print("# https://github.com/rspeer/wordfreq • https://creativecommons.org/licenses/by-sa/4.0/",file=out)
    print("# Changes: ASCII words 3-22 letters, frequency up to 600 cB. Data distributed under CC BY-SA 4.0.",file=out)
    for line in Path(sys.argv[1]).read_text().splitlines():
        print("# "+line,file=out)
    for cost,words in enumerate(buckets[1:601]):
        for word in words:
            if re.fullmatch("[a-z]{3,22}",word):
                print(word,cost,file=out)
