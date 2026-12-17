import json
import re
import unicodedata
import xml.etree.ElementTree as ET
import zipfile
from collections import Counter
from pathlib import Path
from pypdf import PdfReader

SOURCE_DIR = Path(r"E:\note\期末复习\操作系统")
OUTPUT_PATH = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "questions.json"


def norm(s: str) -> str:
    """Normalize Kangxi radicals, full-width spaces/punctuation anomalies, NBSP."""
    s = unicodedata.normalize("NFKC", s)
    return s.replace("\u00a0", " ").replace("\u200b", "").replace("\ufeff", "")


def clean_ws(s: str) -> str:
    lines = [re.sub(r"[ \t]+", " ", ln).strip() for ln in s.splitlines()]
    lines = [ln for ln in lines if ln]
    return "\n".join(lines).strip()


def read_pdf_lines(path: Path) -> list[str]:
    reader = PdfReader(str(path))
    lines = []
    for page in reader.pages:
        txt = norm(page.extract_text() or "")
        for ln in txt.splitlines():
            s = re.sub(r"[ \t]+", " ", ln).strip()
            if s:
                lines.append(s)
    return lines


def read_docx_lines(path: Path) -> list[str]:
    lines = []
    with zipfile.ZipFile(path) as z:
        tree = ET.fromstring(z.read("word/document.xml"))
    w_ns = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"
    for p in tree.iter(f"{w_ns}p"):
        txt = "".join(t.text for t in p.iter(f"{w_ns}t") if t.text)
        txt = norm(txt)
        s = re.sub(r"[ \t]+", " ", txt).strip()
        if s:
            lines.append(s)
    return lines


def extract_tiku_pdf(path: Path) -> list[dict]:
    """Parse 操作系统题库.pdf (9 chapters: single, fill, judge with answers & explanations)."""
    lines = read_pdf_lines(path)
    questions = []

    current_chapter = ""
    current_type = None
    section_counter = 0
    q_buf = None

    def flush_q():
        nonlocal q_buf
        if not q_buf:
            return
        stem = clean_ws("\n".join(q_buf["stem_lines"]))
        stem = re.sub(r"^\d+\s*[、\.]?\s*", "", stem).strip()
        ans = q_buf["answer"].strip()
        exp = clean_ws("\n".join(q_buf["exp_lines"]))
        qtype = q_buf["type"]
        opts = {k: v.strip() for k, v in q_buf["options"].items() if v.strip()}

        if qtype == "judge":
            opts = {"A": "正确 (√)", "B": "错误 (×)"}
            if "√" in ans or "对" in ans or "正确" in ans:
                ans = "A"
            elif "×" in ans or "错" in ans or "错误" in ans:
                ans = "B"
        elif qtype == "single":
            m = re.findall(r"[A-H]", ans.upper())
            ans = "".join(dict.fromkeys(m))
            if len(ans) > 1:
                qtype = "multi"
        elif qtype == "fill":
            blanks = q_buf["blanks"]
            if blanks:
                if len(blanks) == 1:
                    ans = blanks[0][1].strip()
                else:
                    ans = "；".join(f"{k}: {v.strip()}" for k, v in blanks if v.strip())

        if stem:
            questions.append({
                "tag": f"题库·{current_chapter}",
                "year": "章节题库",
                "type": qtype,
                "number": q_buf["number"],
                "question": stem,
                "options": opts,
                "answer": ans,
                "explanation": exp,
            })
        q_buf = None

    i = 0
    while i < len(lines):
        ln = lines[i]

        chap_m = re.match(r"^(第[一二三四五六七八九十\d]+章)\s*(.*)$", ln)
        if chap_m and len(ln) < 40:
            flush_q()
            current_chapter = chap_m.group(1)
            rest = chap_m.group(2).strip()
            if rest:
                ln = rest
            else:
                i += 1
                continue

        sec_m = re.match(r"^[一二三四五六七八九十]+[\.、]\s*(单选题|多选题|填空题|判断题)", ln)
        if sec_m:
            flush_q()
            kind = sec_m.group(1)
            current_type = {"单选题": "single", "多选题": "multi", "填空题": "fill", "判断题": "judge"}[kind]
            section_counter = 0
            i += 1
            continue

        if current_type is None:
            i += 1
            continue

        can_start_new = (q_buf is None) or q_buf["saw_answer"]

        new_q_m = None
        if can_start_new:
            if re.match(r"^\d{1,2}$", ln) and i + 1 < len(lines) and not re.match(r"^(正确答案|我的答案|答案解析|第.+空)", lines[i + 1]):
                num_val = int(ln)
                if 1 <= num_val <= 60:
                    new_q_m = (num_val, "")
            else:
                m = re.match(r"^(\d{1,2})(?!\s*[=×\*xX\d])([^\d].*)$", ln)
                if m:
                    num_val = int(m.group(1))
                    body = m.group(2).strip()
                    if 1 <= num_val <= 60 and not body.startswith(("、", "位", "次", "个", "KB", "MB", "B", "K")):
                        if num_val == section_counter + 1 or (section_counter == 0 and num_val in (1, 21, 29)) or num_val > section_counter:
                            new_q_m = (num_val, body)

        if new_q_m is not None:
            flush_q()
            section_counter += 1
            _, body = new_q_m
            q_buf = {
                "type": current_type,
                "number": section_counter,
                "stem_lines": [body] if body else [],
                "options": {},
                "answer": "",
                "blanks": [],
                "exp_lines": [],
                "saw_answer": False,
                "state": "stem",
                "current_blank": None,
            }
            i += 1
            continue

        if q_buf is None:
            i += 1
            continue

        if ln in ("•", "·"):
            i += 1
            continue

        if ln.startswith("答案解析"):
            q_buf["state"] = "exp"
            rest = re.sub(r"^答案解析[：:]?\s*", "", ln).strip()
            if rest:
                q_buf["exp_lines"].append(rest)
            i += 1
            continue

        if "正确答案" in ln:
            q_buf["saw_answer"] = True
            q_buf["state"] = "answer"
            after_corr = ln.split("正确答案", 1)[1]
            after_corr = re.sub(r"^[：:\s]+", "", after_corr)
            after_corr = re.split(r"我的答案[：:]?", after_corr)[0].strip()
            if after_corr:
                q_buf["answer"] = after_corr
            i += 1
            continue

        if ln.startswith("我的答案"):
            q_buf["state"] = "my_answer"
            i += 1
            continue

        # Option lines: allow empty option text on same line (`• A、`) so next line fills it
        opt_m = re.match(r"^[•·]?\s*([A-H])[、\.]\s*(.*)$", ln)
        if not opt_m:
            opt_m = re.match(r"^[•·]\s*([A-H])\s+(.*)$", ln)
        if opt_m and q_buf["type"] in ("single", "multi") and q_buf["state"] in ("stem", "options"):
            q_buf["state"] = "options"
            key, val = opt_m.group(1), opt_m.group(2).strip()
            q_buf["options"][key] = val
            i += 1
            continue

        blank_m = re.match(r"^(第[一二三四五六七八九十]+空)[：:]?\s*(.*)$", ln)
        if blank_m:
            if q_buf["state"] == "answer":
                q_buf["current_blank"] = blank_m.group(1)
                val = blank_m.group(2).strip()
                q_buf["blanks"].append([q_buf["current_blank"], val])
            i += 1
            continue

        st = q_buf["state"]
        if st == "stem":
            q_buf["stem_lines"].append(ln)
        elif st == "options" and q_buf["options"]:
            last_k = list(q_buf["options"].keys())[-1]
            q_buf["options"][last_k] = (q_buf["options"][last_k] + " " + ln).strip()
        elif st == "answer":
            if q_buf["type"] == "fill" and q_buf["blanks"]:
                q_buf["blanks"][-1][1] = (q_buf["blanks"][-1][1] + " " + ln).strip()
            else:
                q_buf["answer"] = (q_buf["answer"] + " " + ln).strip()
        elif st == "exp":
            q_buf["exp_lines"].append(ln)

        i += 1

    flush_q()
    return questions


def extract_review_pdf(path: Path) -> list[dict]:
    """Parse 操作系统-复习题及参考答案.pdf, filtering handwritten margin OCR noise."""
    reader = PdfReader(str(path))
    questions = []
    current_chapter = ""
    current_type = None
    counter = 0
    q_buf = None

    def flush_q():
        nonlocal q_buf
        if not q_buf:
            return
        stem = clean_ws("\n".join(q_buf["stem_lines"]))
        stem = re.sub(r"^\d+[、\.]\s*", "", stem).strip()
        ans = q_buf["answer"].strip()
        qtype = q_buf["type"]
        opts = q_buf["options"]
        if qtype == "single" and len(ans) > 1:
            qtype = "multi"
        if stem and (qtype == "fill" or len(opts) >= 2):
            questions.append({
                "tag": f"复习题·{current_chapter}",
                "year": "复习题",
                "type": qtype,
                "number": q_buf["number"],
                "question": stem,
                "options": opts,
                "answer": ans,
                "explanation": "",
            })
        q_buf = None

    def extract_inline_choice_answer(text: str) -> tuple[str, str]:
        found = []
        def repl(m):
            letters = re.findall(r"[A-F]", m.group(1).upper())
            if letters:
                found.extend(letters)
                return "(   )"
            return m.group(0)
        new_text = re.sub(r"\(\s*([A-Fa-f]{1,4}(?:\s*[和与,、]\s*[A-Fa-f])*)\s*\)", repl, text)
        return new_text, "".join(dict.fromkeys(found))

    for page in reader.pages:
        raw = norm(page.extract_text() or "")
        page_lines = [re.sub(r"[ \t]+", " ", l).strip() for l in raw.splitlines() if l.strip()]

        clean_lines = []
        for l in page_lines:
            if re.match(r"^[A-Za-z0-9\s\.\,\-\+\*\/=×√θ∅∞≈→←↑↓¥]+$", l) and not re.match(r"^[A-F][\.、\s]", l) and not re.match(r"^\d+\s+\d+", l):
                if len(l) < 12 and not re.match(r"^[A-F]\s+.{3,}$", l):
                    continue
            if any(bad in l for bad in ["运河→", "阴塞", "就诸", "顺店", "态→", "G B U", "GBU", "响品", "创: 内存", "爸创", "空正", "丹 “", "喔c"]):
                continue
            clean_lines.append(l)

        i = 0
        while i < len(clean_lines):
            ln = clean_lines[i]

            chap_m = re.match(r"^(第[一二三四五六七八九十\d、]+章)\s*(?:复习题)?$", ln)
            if chap_m:
                flush_q()
                current_chapter = chap_m.group(1)
                current_type = None
                counter = 0
                i += 1
                continue

            sec_m = re.match(r"^[12345][、\.]\s*(选择题|填空题)", ln)
            if sec_m:
                flush_q()
                current_type = "single" if sec_m.group(1) == "选择题" else "fill"
                counter = 0
                i += 1
                continue

            if current_type is None:
                i += 1
                continue

            qm = re.match(r"^(\d{1,2})[、]\s*(.+)$", ln)
            if qm:
                flush_q()
                counter += 1
                body = qm.group(2).strip()
                if current_type == "single":
                    cleaned_body, ans = extract_inline_choice_answer(body)
                    q_buf = {
                        "type": "single",
                        "number": counter,
                        "stem_lines": [cleaned_body],
                        "options": {},
                        "answer": ans,
                        "state": "stem",
                    }
                else:
                    answers = []
                    def blank_repl(m):
                        inner = m.group(1).strip()
                        if inner and len(inner) <= 40:
                            answers.append(inner)
                            return "(    )"
                        return m.group(0)
                    cleaned_body = re.sub(r"\(([^()]{1,40})\)", blank_repl, body)
                    q_buf = {
                        "type": "fill",
                        "number": counter,
                        "stem_lines": [cleaned_body],
                        "options": {},
                        "answer": "；".join(answers),
                        "state": "stem",
                    }
                i += 1
                continue

            if q_buf is None:
                i += 1
                continue

            if q_buf["type"] == "single" and re.match(r"^[A-F][\.、\s]\s*\S", ln):
                parts = re.split(r"(?:^|\s+)(?=[A-F](?:[\.、]\s*|\s+)(?=\S))", ln)
                parsed_any = False
                for part in parts:
                    part = part.strip()
                    om = re.match(r"^([A-F])(?:[\.、]\s*|\s+)(.+)$", part)
                    if om:
                        k, v = om.group(1), om.group(2).strip()
                        if k not in q_buf["options"] or q_buf["state"] == "stem":
                            q_buf["options"][k] = v
                            parsed_any = True
                if parsed_any:
                    q_buf["state"] = "options"
                    i += 1
                    continue

            if q_buf["state"] == "stem":
                if q_buf["type"] == "single":
                    cleaned_ln, ans2 = extract_inline_choice_answer(ln)
                    if ans2 and not q_buf["answer"]:
                        q_buf["answer"] = ans2
                    elif ans2 and ans2 != q_buf["answer"]:
                        q_buf["answer"] += ans2
                    q_buf["stem_lines"].append(cleaned_ln)
                else:
                    answers2 = []
                    def blank_repl2(m):
                        inner = m.group(1).strip()
                        if inner and len(inner) <= 40:
                            answers2.append(inner)
                            return "(    )"
                        return m.group(0)
                    cleaned_ln = re.sub(r"\(([^()]{1,40})\)", blank_repl2, ln)
                    if answers2:
                        q_buf["answer"] = (q_buf["answer"] + "；" + "；".join(answers2)).strip("；")
                    q_buf["stem_lines"].append(cleaned_ln)
            elif q_buf["state"] == "options":
                if re.match(r"^(页号|段号|\d+\s+\d+)", ln):
                    q_buf["stem_lines"].append(ln)
                elif len(ln) > 4 and not re.match(r"^[A-Za-z0-9\s\.\-\+\*×=]+$", ln):
                    if q_buf["options"]:
                        last_k = list(q_buf["options"].keys())[-1]
                        q_buf["options"][last_k] += " " + ln

            i += 1

    flush_q()
    return questions


def clean_exam_lines(lines: list[str]) -> list[str]:
    cleaned = []
    for ln in lines:
        if any(p in ln for p in [
            "太原理工大学", "历年原件整理", "作答说明:", "姓名:", "注意事项:",
            "考试方式:", "考试日期:", "考试时间:", "适用专业:", "总分:", "共4页", "共6页",
            "编辑 原图", "山 品", "业 品", "文档部分内容可能由 AI 生成", "结合文档中", "补充说明:",
            "考试信息", "2025 · 操作系统R", "2025年历年试卷", "A卷;原卷考试日期", "2020级操作系统试卷"
        ]):
            continue
        if re.match(r"^第\s*\d+\s*页(?:\s*共\s*\d+\s*页)?$", ln):
            continue
        if "密封线" in ln:
            continue
        if ln in ("题 号", "一", "二", "三", "四", "五", "六", "七", "八", "九", "总 分", "得 分", "题号", "答案", "品", "、", "2(", "误 × )", "错误 × )"):
            continue
        # Only strip grid numbers 1..20 if right under answer-grid before Q1? Wait: table cells can also be numbers!
        # Let's NOT blindly strip single digits everywhere, because 2025/2023/2020 tables contain "0", "1", "2", "3", "4", "5", "8"!
        cleaned.append(ln)
    return cleaned


def parse_numbered_exam(lines: list[str], year: str, tag: str) -> list[dict]:
    """Parser for numbered exam papers (2025 PDF, 2023 DOCX)."""
    lines = clean_exam_lines(lines)
    questions = []
    current_type = None
    counter = 0
    q_buf = None
    in_answer_grid = False

    def flush_q():
        nonlocal q_buf
        if not q_buf:
            return
        stem = clean_ws("\n".join(q_buf["stem_lines"]))
        stem = re.sub(r"^\d+\s*[、\.]\s*", "", stem).strip()
        qtype = q_buf["type"]
        opts = {k: v.strip() for k, v in q_buf["options"].items() if v.strip()}
        if qtype == "judge":
            opts = {"A": "正确 (√)", "B": "错误 (×)"}
            stem = re.sub(r"^\(\s*\)\s*", "", stem).strip()
        if stem:
            questions.append({
                "tag": tag,
                "year": year,
                "type": qtype,
                "number": q_buf["number"],
                "question": stem,
                "options": opts,
                "answer": q_buf["answer"].strip(),
                "explanation": "",
            })
        q_buf = None

    for ln in lines:
        ln_sec = re.sub(r"^得\s*分\s*", "", ln)
        sec_m = re.match(r"^[一二三四五六七八九十]+\s*[、\.]\s*(判断题|单项选择题|选择题|多选题|填空题|简答题|应用题|综合应用题|设计题|分析题)", ln_sec)
        if sec_m:
            flush_q()
            label = sec_m.group(1)
            current_type = {
                "判断题": "judge",
                "单项选择题": "single",
                "选择题": "single",
                "多选题": "multi",
                "填空题": "fill",
            }.get(label, "essay")
            counter = 0
            in_answer_grid = (label in ("判断题", "单项选择题") and q_buf is None)
            continue

        if current_type is None:
            continue

        # Skip answer grid cells (1..20) before question 1 starts
        if q_buf is None and re.match(r"^\d{1,2}$", ln):
            continue

        qm = re.match(r"^(\d{1,2})\s*[、\.]\s*(.+)$", ln)
        is_valid_q_start = False
        if qm:
            num_val = int(qm.group(1))
            body = qm.group(2).strip()
            # In essay questions, ignore sub-lists like `1. 非抢占...` or `1. ...` when num_val != counter + 1 unless 2023 Q2/Q3 out-of-order
            if current_type == "essay":
                if num_val == counter + 1 or (year == "2023" and num_val in (2, 3) and len(body) > 8):
                    is_valid_q_start = True
            else:
                if num_val == counter + 1 or (num_val > counter and num_val <= 25) or (q_buf is not None and len(q_buf["options"]) >= 4 and num_val <= 25):
                    is_valid_q_start = True

        if is_valid_q_start:
            flush_q()
            counter += 1
            q_buf = {
                "type": current_type,
                "number": counter,
                "stem_lines": [qm.group(2).strip()],
                "options": {},
                "answer": "",
                "state": "stem",
            }
            continue

        if q_buf is None:
            continue

        if current_type == "single":
            has_inline_opts = bool(re.search(r"(?:^|\s)[A-D]\s*[、\.]", ln) and re.search(r"\s[B-D]\s*[、\.]", ln))
            if has_inline_opts:
                q_buf["state"] = "options"
                parts = re.split(r"\s+(?=[A-D]\s*[、\.])", ln)
                for p in parts:
                    om = re.match(r"^([A-D])\s*[、\.]\s*(.+)$", p.strip())
                    if om:
                        q_buf["options"][om.group(1)] = om.group(2).strip()
                continue

            opt_m = re.match(r"^([A-D])\s*[、\.]\s*(.*)$", ln)
            if opt_m:
                q_buf["state"] = "options"
                q_buf["options"][opt_m.group(1)] = opt_m.group(2).strip()
                continue

            if q_buf["state"] == "options" and q_buf["options"] and len(q_buf["options"]) < 4:
                last_k = list(q_buf["options"].keys())[-1]
                q_buf["options"][last_k] = (q_buf["options"][last_k] + " " + ln).strip()
                continue

        q_buf["stem_lines"].append(ln)

    flush_q()
    return questions


def parse_unnumbered_docx_exam(lines: list[str], year: str, tag: str) -> list[dict]:
    """Parser for 2020操作系统.docx, 17级 2020操作系统补考.docx, 2018操作系统.docx."""
    lines = clean_exam_lines(lines)
    questions = []
    current_type = None
    counter = 0
    q_buf = None

    def flush_q():
        nonlocal q_buf
        if not q_buf:
            return
        stem = clean_ws("\n".join(q_buf["stem_lines"]))
        exp = ""
        hint_m = re.search(r"\(文档提示[：:](.+?)\)$", stem)
        ans = q_buf["answer"].strip()
        if hint_m:
            exp = hint_m.group(1).strip()
            stem = stem[:hint_m.start()].strip()
            if q_buf["type"] == "judge":
                if exp.startswith("正确"):
                    ans = "A"
                elif exp.startswith("错误"):
                    ans = "B"

        qtype = q_buf["type"]
        opts = {k: v.strip() for k, v in q_buf["options"].items() if v.strip()}
        if qtype == "judge":
            opts = {"A": "正确 (√)", "B": "错误 (×)"}
        if stem:
            questions.append({
                "tag": tag,
                "year": year,
                "type": qtype,
                "number": q_buf["number"],
                "question": stem,
                "options": opts,
                "answer": ans,
                "explanation": exp,
            })
        q_buf = None

    for ln in lines:
        sec_m = re.match(r"^[一二三四五六七八九十]+\s*[、\.]\s*(判断题|单项选择题|选择题|多选题|填空题|简答题|应用题|综合应用题|设计题|分析题)", ln)
        if sec_m:
            flush_q()
            label = sec_m.group(1)
            current_type = {
                "判断题": "judge",
                "单项选择题": "single",
                "选择题": "single",
                "多选题": "multi",
                "填空题": "fill",
            }.get(label, "essay")
            counter = 0
            continue

        if current_type is None:
            continue

        # Skip answer grid 1..10 in 17级 2020补考 judge section
        if current_type == "judge" and re.match(r"^\d{1,2}$", ln):
            continue

        if current_type == "single":
            has_inline_opts = bool(re.search(r"A\s*[、\.]", ln) and re.search(r"B\s*[、\.]", ln))
            if has_inline_opts:
                split_a = re.split(r"(?=A\s*[、\.])", ln, maxsplit=1)
                if len(split_a) == 2 and not ln.startswith("A"):
                    flush_q()
                    counter += 1
                    stem_part = re.sub(r"^\((?:文档关联题目|结合文档答案线索补充完整题目，共\d+小题)\)\s*", "", split_a[0].strip())
                    q_buf = {"type": "single", "number": counter, "stem_lines": [stem_part], "options": {}, "answer": "", "state": "options"}
                    opts_part = split_a[1]
                else:
                    opts_part = ln
                    if q_buf is None:
                        continue
                    q_buf["state"] = "options"
                parts = re.split(r"\s+(?=[A-D]\s*[、\.])", opts_part)
                for p in parts:
                    om = re.match(r"^([A-D])\s*[、\.]\s*(.+)$", p.strip())
                    if om:
                        q_buf["options"][om.group(1)] = om.group(2).strip()
                continue

            opt_m = re.match(r"^([A-D])\s*[、\.]\s*(.+)$", ln)
            if opt_m and q_buf is not None:
                q_buf["state"] = "options"
                q_buf["options"][opt_m.group(1)] = opt_m.group(2).strip()
                continue

            # New unnumbered single-choice question
            if q_buf is None or len(q_buf["options"]) >= 4:
                flush_q()
                counter += 1
                q_buf = {"type": "single", "number": counter, "stem_lines": [ln], "options": {}, "answer": "", "state": "stem"}
            else:
                q_buf["stem_lines"].append(ln)
            continue

        if current_type in ("judge", "fill"):
            # Each paragraph in docx is 1 question
            flush_q()
            counter += 1
            q_buf = {"type": current_type, "number": counter, "stem_lines": [ln], "options": {}, "answer": "", "state": "stem"}
            continue

        if current_type == "essay":
            # In 2020/2018/2020补考 docx, each essay prompt is 1 paragraph, EXCEPT when followed by a table or sub-question!
            is_table_or_cont = (
                q_buf is not None and (
                    re.match(r"^(表\d|段号|段长度|段基址|段内地址|作业号|提交时间|执行时间|试求|试以|试计算|\d+(?:\.\d+)?$|-+$)", ln)
                )
            )
            if is_table_or_cont:
                q_buf["stem_lines"].append(ln)
            else:
                flush_q()
                counter += 1
                q_buf = {"type": "essay", "number": counter, "stem_lines": [ln], "options": {}, "answer": "", "state": "stem"}

    flush_q()
    return questions


def fix_23_docx_lines(lines: list[str]) -> list[str]:
    fixed = []
    i = 0
    while i < len(lines):
        ln = lines[i]
        # Join split option line like `A、将这个文件复制到Wang` + `目录下，并仍使用原来的文件名`
        if i + 1 < len(lines) and re.match(r"^[A-D]、", ln) and not re.match(r"^[A-D\d]", lines[i + 1]) and lines[i + 1].startswith("目录下"):
            ln = ln + lines[i + 1]
            i += 1
        if "进程和程序最根本的区别在于" in ln and "资源的按序分配策略" in ln:
            parts = re.split(r"(?=资源的按序分配策略|若记录型信号量|在可变分区存储管理系统)", ln)
            nums = ["6、", "7、", "8、", "9、"]
            for idx, p in enumerate(parts):
                p = p.strip()
                if p:
                    fixed.append((nums[idx] if idx < len(nums) else "") + p)
            i += 1
            continue
        if "资源的按序分配策略可以破坏" in ln and ("C、" in ln or "D、" in ln):
            a, b = re.split(r"(?=资源的按序分配策略可以破坏)", ln, maxsplit=1)
            fixed.append(a.strip())
            fixed.append("7、" + b.strip())
            i += 1
            continue
        if "若记录型信号量" in ln and "A、" in ln:
            a, b = re.split(r"(?=若记录型信号量)", ln, maxsplit=1)
            fixed.append(a.strip())
            fixed.append("8、" + b.strip())
            i += 1
            continue
        if "在可变分区存储管理系统中的拼接技术" in ln and "A" in ln:
            a, b = re.split(r"(?=在可变分区存储管理系统中的拼接技术)", ln, maxsplit=1)
            fixed.append(a.strip())
            fixed.append("9、" + b.strip())
            i += 1
            continue
        if "采用分页式存储管理方案进行存储分配时" in ln and "D" in ln:
            a, b = re.split(r"(?=、?采用分页式存储管理方案进行存储分配时)", ln, maxsplit=1)
            fixed.append(a.strip())
            fixed.append("11、" + b.lstrip("、").strip())
            i += 1
            continue

        ln = re.sub(r"^、某段式存储系统的段表内容", "10、某段式存储系统的段表内容", ln)
        ln = re.sub(r"^、采用分页式存储管理方案", "11、采用分页式存储管理方案", ln)
        ln = re.sub(r"^2、下面的页面置换算法", "12、下面的页面置换算法", ln)
        ln = re.sub(r"^3、采\s*用SPOOLing", "13、采用SPOOLing", ln)
        ln = re.sub(r"^4、在下图所示的树形目录结构中", "14、在下图所示的树形目录结构中", ln)
        ln = re.sub(r"^进程和程序最根本的区别在于", "6、进程和程序最根本的区别在于", ln)
        ln = re.sub(r"^资源的按序分配策略可以破坏", "7、资源的按序分配策略可以破坏", ln)
        fixed.append(ln)
        i += 1
    return fixed


def main():
    all_questions = []

    tiku_qs = extract_tiku_pdf(SOURCE_DIR / "操作系统题库.pdf")
    print(f"操作系统题库.pdf -> {len(tiku_qs)} questions")
    all_questions.extend(tiku_qs)

    review_qs = extract_review_pdf(SOURCE_DIR / "操作系统-复习题及参考答案.pdf")
    print(f"操作系统-复习题及参考答案.pdf -> {len(review_qs)} questions")
    all_questions.extend(review_qs)

    exam_2025 = parse_numbered_exam(read_pdf_lines(SOURCE_DIR / "2025年_操作系统.pdf"), "2025", "2025年期末A卷")
    print(f"2025年_操作系统.pdf -> {len(exam_2025)} questions")
    all_questions.extend(exam_2025)

    exam_2023 = parse_numbered_exam(fix_23_docx_lines(read_docx_lines(SOURCE_DIR / "23操作系统.docx")), "2023", "2023年期末A卷")
    print(f"23操作系统.docx -> {len(exam_2023)} questions")
    all_questions.extend(exam_2023)

    exam_2020 = parse_unnumbered_docx_exam(read_docx_lines(SOURCE_DIR / "2020操作系统.docx"), "2020", "2020年期末卷")
    print(f"2020操作系统.docx -> {len(exam_2020)} questions")
    all_questions.extend(exam_2020)

    exam_2020_bk = parse_unnumbered_docx_exam(read_docx_lines(SOURCE_DIR / "17级 2020操作系统补考.docx"), "2020", "2020年补考卷")
    print(f"17级 2020操作系统补考.docx -> {len(exam_2020_bk)} questions")
    all_questions.extend(exam_2020_bk)

    exam_2018 = parse_unnumbered_docx_exam(read_docx_lines(SOURCE_DIR / "2018操作系统.docx"), "2018", "2018年补考B卷")
    print(f"2018操作系统.docx -> {len(exam_2018)} questions")
    all_questions.extend(exam_2018)

    tag_counters = Counter()
    for q in all_questions:
        tag_counters[q["tag"]] += 1
        q["number"] = tag_counters[q["tag"]]

    OUTPUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with open(OUTPUT_PATH, "w", encoding="utf-8") as f:
        json.dump(all_questions, f, ensure_ascii=False, indent=2)

    print("\n=== SUMMARY ===")
    print("Total questions:", len(all_questions))
    by_year_type = Counter((q["year"], q["type"]) for q in all_questions)
    for (yr, tp), cnt in sorted(by_year_type.items()):
        print(f"  year={yr:8s} | type={tp:6s} | count={cnt}")

    empty_q = [q for q in all_questions if not q["question"].strip()]
    bad_obj = [q for q in all_questions if q["type"] in ("single", "multi", "judge") and len(q["options"]) < 2]
    print(f"\nValidation: empty_question={len(empty_q)}, objective_with_lt2_options={len(bad_obj)}")
    for b in bad_obj[:10]:
        print("  BAD OBJ:", b["tag"], b["number"], b["question"][:60], "opts=", b["options"])


if __name__ == "__main__":
    main()
