"""Markdown preview panel using QTextBrowser (lightweight, no QtWebEngine)."""
from __future__ import annotations

import re

from PySide6.QtCore import Qt, Signal, QUrl
from PySide6.QtWidgets import QTextBrowser

from ..db import _db_dir


def _img_tag(src: str) -> str:
    if src.startswith(("http://", "https://")):
        return f'<img src="{src}" style="max-width:100%;"/>'
    p = (_db_dir() / src).resolve()
    if p.exists():
        url = QUrl.fromLocalFile(str(p)).toString()
        return f'<img src="{url}" style="max-width:100%;"/>'
    return f'<span style="color:#888;font-style:italic">[image missing: {src}]</span>'


def _highlight_code(code: str, lang: str = "") -> str:
    """Very lightweight syntax highlight: comments, strings, numbers, keywords."""
    import html as _html
    out = []
    for line in code.split("\n"):
        # comments (Python #, //, --)
        if re.match(r"^\s*(#|//|--)", line):
            out.append(f"<span style='color:#6a9955;font-style:italic;'>{_html.escape(line)}</span>")
            continue
        # strings
        line = _html.escape(line)
        line = re.sub(r"(&quot;.*?&quot;|'.*?'|\".*?\")", r"<span style='color:#ce9178;'>\1</span>", line)
        # numbers
        line = re.sub(r"\b(\d+)\b", r"<span style='color:#b5cea8;'>\1</span>", line)
        # keywords
        for kw in ("def", "class", "import", "from", "return", "if", "else", "elif", "for", "while",
                   "in", "not", "and", "or", "True", "False", "None", "self", "public", "private",
                   "void", "int", "string", "new", "if", "else", "function", "var", "let", "const"):
            line = re.sub(rf"\b({kw})\b", r"<span style='color:#569cd6;'>\1</span>", line)
        out.append(line)
    return "<br>".join(out)


def md_to_html(md: str, dark: bool = False) -> str:
    """Very small markdown -> html converter (headings, bold, italic, code,
    inline code, bullet lists, line breaks). Good enough for live preview."""
    code_bg = "#1e1e1e" if dark else "#f0f0f0"
    code_color = "#d4d4d4" if dark else "inherit"
    lines = md.split("\n")
    out: list[str] = []
    in_list = False
    in_quote = False
    i = 0
    while i < len(lines):
        s = lines[i].rstrip()
        # fenced code block
        if s.startswith("```"):
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            i += 1
            code_lines = []
            while i < len(lines) and not lines[i].rstrip().startswith("```"):
                code_lines.append(lines[i])
                i += 1
            i += 1  # skip closing ```
            out.append(
                "<pre style='background:#1e1e1e;color:#d4d4d4;padding:10px;border-radius:6px;"
                "overflow-x:auto;font-family:Consolas,monospace;font-size:13px;border-left:3px solid #0969da;'>"
                f"{_highlight_code(chr(10).join(code_lines))}</pre>"
            )
            continue
        # table detection: a | b | c row followed by |---|---|
        if "|" in s and i + 1 < len(lines) and re.match(r"^\s*\|?[\s:|-]+\|[\s:|-]*$", lines[i+1]):
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            rows = []
            # header
            cells = [c.strip() for c in s.strip().strip("|").split("|")]
            rows.append(cells)
            i += 2  # skip separator
            while i < len(lines) and "|" in lines[i]:
                rows.append([c.strip() for c in lines[i].strip().strip("|").split("|")])
                i += 1
            html = ["<table border='1' cellspacing='0' cellpadding='6' style='border-collapse:collapse;margin:6px 0;'>"]
            for ridx, row in enumerate(rows):
                tag = "th" if ridx == 0 else "td"
                html.append("<tr>" + "".join(f"<{tag}>{_inline(c)}</{tag}>" for c in row) + "</tr>")
            html.append("</table>")
            out.extend(html)
            continue
        if s.startswith("### "):
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            out.append(f"<h3>{_inline(s[4:])}</h3>")
        elif s.startswith("## "):
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            out.append(f"<h2>{_inline(s[3:])}</h2>")
        elif s.startswith("# "):
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            out.append(f"<h1>{_inline(s[2:])}</h1>")
        elif s.startswith("> "):
            if in_list: out.append("</ul>"); in_list = False
            if not in_quote: out.append("<blockquote style='border-left:3px solid #888;padding-left:10px;color:#666;margin:6px 0;'>"); in_quote = True
            out.append(f"<div>{_inline(s[2:])}</div>")
        elif re.match(r"^\s*---+\s*$", s) or re.match(r"^\s*\*\*\*+\s*$", s):
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            out.append("<hr style='border:none;border-top:1px solid #ccc;margin:12px 0;'>")
        elif s.startswith("- ") or s.startswith("* "):
            if in_quote: out.append("</blockquote>"); in_quote = False
            if not in_list: out.append("<ul>"); in_list = True
            inner = s[2:]
            if inner.startswith("[ ] "):
                out.append(f'<li style="list-style:none;margin-left:-18px">☐ {_inline(inner[4:])}</li>')
            elif inner.startswith("[x] ") or inner.startswith("[X] "):
                out.append(f'<li style="list-style:none;margin-left:-18px">☑ {_inline(inner[4:])}</li>')
            else:
                out.append(f"<li>{_inline(inner)}</li>")
        elif s.strip() == "":
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            out.append("<br>")
        else:
            if in_list: out.append("</ul>"); in_list = False
            if in_quote: out.append("</blockquote>"); in_quote = False
            out.append(f"<p>{_inline(s)}</p>")
        i += 1
    if in_list:
        out.append("</ul>")
    if in_quote:
        out.append("</blockquote>")
    body = "\n".join(out)
    return f"<html><body style='font-family:Segoe UI,sans-serif;font-size:14px;line-height:1.5;'>{body}</body></html>"


_WIKI_RE = re.compile(r"\[\[([^\]]+)\]\]")
_IMG_RE = re.compile(r"!\[([^\]]*)\]\(([^)]+)\)")
_LINK_RE = re.compile(r"\[([^\]]+)\]\((https?://[^)]+)\)")


def _inline(s: str) -> str:
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = _IMG_RE.sub(lambda m: _img_tag(m.group(2)), s)
    s = _LINK_RE.sub(r'<a href="\2">\1</a>', s)
    # bare URLs not already in a link
    s = re.sub(r"(?<!['\">])(https?://[^\s<]+)", r'<a href="\1">\1</a>', s)
    s = _WIKI_RE.sub(r'<a href="note://\1">\1</a>', s)
    s = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", s)
    s = re.sub(r"(?<!\*)\*([^*]+)\*(?!\*)", r"<i>\1</i>", s)
    s = re.sub(r"`([^`]+)`", rf"<code style='background:{code_bg};color:{code_color};padding:1px 4px;border-radius:3px;'>\1</code>", s)
    return s


class PreviewPanel(QTextBrowser):
    wiki_link_clicked = Signal(str)

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setOpenExternalLinks(False)
        self.anchorClicked.connect(self._on_anchor)
        self.setStyleSheet("QTextBrowser { border: none; background: transparent; }")

    def set_markdown(self, md: str, dark: bool = False) -> None:
        self.setHtml(md_to_html(md, dark))

    def _on_anchor(self, url) -> None:
        q = url.toString()
        if q.startswith("note://"):
            from urllib.parse import unquote
            self.wiki_link_clicked.emit(unquote(q[7:]))
