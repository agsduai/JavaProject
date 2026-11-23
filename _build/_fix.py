# -*- coding: utf-8 -*-
import io

p = r"D:/Javalianxi/_build/_new/ch81_l2.py"
t = io.open(p, encoding="utf-8").read()
bad_open = "r" + "\\'" * 3
bad_close = "\\'" * 3 + ","
print("open count", t.count(bad_open), "close count", t.count(bad_close))
t = t.replace(bad_open, "r'''").replace(bad_close, "''',")
io.open(p, "w", encoding="utf-8", newline="\n").write(t)
print("remaining backslash-quote:", t.count("\\'"))
import ast
ast.parse(t)
print("syntax ok")
