from pathlib import Path
import sys
page = int(sys.argv[1]) if len(sys.argv) > 1 else 4096
if page not in (4096, 16384):
    raise ValueError("unsupported page size")
a=Path("configure").read_text().splitlines()
n=0
for i,line in enumerate(a):
    if "cannot run test program while cross compiling" in line:
        a[i-2:i+2]=[["posix_mq=no",":","has_gnu_hash=yes","has_pr_set_ptracer=yes","has_cma=no","has_fsgsbase=no",f"sysconf_pagesize={page}"][n],"","",""]
        n+=1
assert n==7
Path("configure-arm").write_text("\n".join(a)+"\n")
