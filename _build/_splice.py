# -*- coding: utf-8 -*-
import io

p = r"D:/Javalianxi/_build/_new/ch81_l2.py"
t = io.open(p, encoding="utf-8").read()
new_code = io.open(r"D:/Javalianxi/_build/_new/ch81_l2_ddd.txt",
                   encoding="utf-8").read().rstrip("\n")

anchor = t.find('cls="DelayedDoubleDelete"')
assert anchor > 0, "anchor not found"
start = t.find("code=r'''", anchor)
assert start > 0, "code start not found"
begin = start + len("code=r'''")
end = t.find("'''", begin)
assert end > 0, "code end not found"
old = t[begin:end]
assert "scenarioDelayed" in old, "wrong block"

t = t[:begin] + "\n" + new_code + "\n" + t[end:]
io.open(p, "w", encoding="utf-8", newline="\n").write(t)
print("replaced %d chars -> %d chars" % (len(old), len(new_code)))
import ast
ast.parse(t)
print("syntax ok")
