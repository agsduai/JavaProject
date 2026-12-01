# -*- coding: utf-8 -*-
"""Relevance check: does each lesson's exercise text actually reference the lesson's own topic?
Heuristic: signature identifiers (API names) from the lesson's code, or title keywords,
must appear in the exercise block; otherwise flag for manual review."""
import io, os, re, collections

SRC = r"D:\Javalianxi\JavaProject\src\main\java\com\heima"

def read(p):
    return io.open(p, encoding="utf-8", errors="replace").read()

GENERIC = {"String", "System", "Math", "Integer", "Double", "Boolean", "Long", "Char",
           "Arrays", "List", "ArrayList", "Map", "HashMap", "Set", "HashSet", "Exception",
           "RuntimeException", "Thread", "Scanner", "Main", "Demo", "Test", "App", "public",
           "static", "void", "class", "int", "double", "boolean", "long", "char", "byte",
           "short", "float", "new", "return", "this", "null", "true", "false", "Java"}

flags = []
for d in sorted(os.listdir(SRC)):
    if not re.fullmatch(r"ch\d+", d):
        continue
    dh = os.path.join(SRC, d)
    for f in sorted(os.listdir(dh)):
        if not f.endswith(".java"):
            continue
        t = read(os.path.join(dh, f))
        ex = re.search(r"课后练习题（无参考答案）\n \* -{5,}\n(.*?)\n \* ={5,}", t, re.S)
        title_m = re.search(r"课名：\s*(.+)", t)
        if not ex or not title_m:
            continue
        ex_text = re.sub(r"^\s*\*\s?", "", ex.group(1), flags=re.M)
        title = title_m.group(1).strip()

        # code section = between 示例代码 marker and 课后练习题 marker
        code_m = re.search(r"// =+ 示例代码 =+\n(.*?)\n/\*\n \* =+\n \* 课后练习题", t, re.S)
        code = code_m.group(1) if code_m else ""

        # signature identifiers: CamelCase or ALL_CAPS appearing >=2 times in code
        ids = re.findall(r"\b([A-Z][A-Za-z0-9_]{2,})\b", code)
        caps = re.findall(r"\b([A-Z][A-Z0-9_]{2,})\b", code)
        cnt = collections.Counter(ids + caps)
        sig = [k for k, v in cnt.items() if v >= 2 and k not in GENERIC and not k.isupper()]

        # Chinese keywords from title (>=2 chars, exclude generic words)
        stop = {"练习", "入门", "综合", "案例", "与", "和", "的", "两个", "一道", "三道", "四道", "作业",
                "其他", "常见", "特点", "细节", "注意事项", "关键字", "本质", "概述", "介绍", "全景", "第", "课"}
        toks = [w for w in re.split(r"[\s：:（）()、，,。？?/·—-]+", title) if len(w) >= 2 and w not in stop]

        hit_id = [k for k in sig if k in ex_text]
        hit_tok = [w for w in toks if w in ex_text]
        if not hit_id and not hit_tok:
            flags.append((d, f, title, sig[:6], toks[:6]))

print("lessons where exercises reference neither code identifiers nor title keywords: %d / 982" % len(flags))
for d, f, title, sig, toks in flags:
    print("  %s/%s 课名[%s] sig=%s toks=%s" % (d, f, title, sig, toks))
