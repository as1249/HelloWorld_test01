# -*- coding: utf-8 -*-
"""
生成《Linux 服务器安全监控与审计平台》核心模块（日志安全审计）用例图。
输出：CoreModule.png（2400x1680，2 倍超采样）；同时配套 CoreModule.puml 便于后续编辑。
运行：python generate_usecase.py
"""
import math
import os
from PIL import Image, ImageDraw, ImageFont

W, H = 2400, 1620
S = 2  # 超采样倍数

FONT_DIR = r"C:\Windows\Fonts"
F_REG = os.path.join(FONT_DIR, "msyh.ttc")
F_BOLD = os.path.join(FONT_DIR, "msyhbd.ttc")


def font(size, bold=False):
    return ImageFont.truetype(F_BOLD if bold else F_REG, size * S)


# ---------- 颜色 ----------
BG = "#FFFFFF"
BOUND_FILL = "#FAFCFF"
BOUND_LINE = "#9DB2CC"
TITLE = "#0F2440"
SUBTITLE = "#5B6B80"
UC_FILL = "#E9F2FC"
UC_LINE = "#2F5D9E"
TEXT = "#12294A"
DASH = "#5C6F87"
ACTOR = "#1F3B66"
MUTED = "#64748B"

F_MAIN = font(40, True)
F_SUB = font(22)
F_UC = font(26)
F_UC_SMALL = font(23)
F_REL = font(21)
F_ACTOR = font(26, True)
F_STEREO = font(19)
F_LEGEND = font(21)
F_SMALL = font(20)

img = Image.new("RGB", (W * S, H * S), BG)
d = ImageDraw.Draw(img)


def sc(v):
    return int(round(v * S))


def ellipse_edge(cx, cy, rx, ry, tx, ty):
    """求从椭圆中心指向 (tx,ty) 的射线与椭圆边界的交点。"""
    dx, dy = tx - cx, ty - cy
    if dx == 0 and dy == 0:
        return cx, cy
    t = 1.0 / math.sqrt((dx / rx) ** 2 + (dy / ry) ** 2)
    return cx + dx * t, cy + dy * t


def dashed_line(p1, p2, color=DASH, width=2, dash=11, gap=8):
    x1, y1 = p1
    x2, y2 = p2
    length = math.hypot(x2 - x1, y2 - y1)
    if length == 0:
        return
    ux, uy = (x2 - x1) / length, (y2 - y1) / length
    pos = 0.0
    while pos < length:
        end = min(pos + dash, length)
        d.line([(sc(x1 + ux * pos), sc(y1 + uy * pos)),
                (sc(x1 + ux * end), sc(y1 + uy * end))],
               fill=color, width=width * S)
        pos = end + gap


def open_arrow(tip, from_pt, color=DASH, size=24):
    """include / extend 使用的开放式箭头。"""
    tx, ty = tip
    fx, fy = from_pt
    ang = math.atan2(ty - fy, tx - fx)
    for delta in (math.radians(152), math.radians(-152)):
        d.line([(sc(tx), sc(ty)),
                (sc(tx + size * math.cos(ang + delta)),
                 sc(ty + size * math.sin(ang + delta)))],
               fill=color, width=2 * S)


def hollow_triangle(tip, from_pt, color=UC_LINE, size=17):
    """泛化的空心三角箭头。"""
    tx, ty = tip
    fx, fy = from_pt
    ang = math.atan2(ty - fy, tx - fx)
    bx, by = tx - size * math.cos(ang), ty - size * math.sin(ang)
    px, py = -math.sin(ang) * size * 0.62, math.cos(ang) * size * 0.62
    p1 = (bx + px, by + py)
    p2 = (bx - px, by - py)
    d.polygon([(sc(tx), sc(ty)), (sc(p1[0]), sc(p1[1])), (sc(p2[0]), sc(p2[1]))],
              fill=BG, outline=color, width=2 * S)


def text_center(x, y, s, f, fill=TEXT):
    d.text((sc(x), sc(y)), s, font=f, fill=fill, anchor="mm")


def label(x, y, s, f=F_REL, fill=DASH, anchor="mm"):
    """带白色底衬的关系标签，避免压线。"""
    bbox = d.textbbox((0, 0), s, font=f, anchor=anchor)
    pad = 6 * S
    d.rectangle([bbox[0] + sc(x) - pad, bbox[1] + sc(y) - pad,
                 bbox[2] + sc(x) + pad, bbox[3] + sc(y) + pad], fill=BG)
    d.text((sc(x), sc(y)), s, font=f, fill=fill, anchor=anchor)


def draw_actor(cx, top, name, stereotype=None):
    """绘制 UML 参与者（火柴人）。top 为头顶纵坐标。"""
    head_r = 22
    head_cy = top + head_r
    d.ellipse([sc(cx - head_r), sc(head_cy - head_r),
               sc(cx + head_r), sc(head_cy + head_r)],
              outline=ACTOR, width=3 * S, fill=BG)
    body_top = head_cy + head_r
    body_bottom = body_top + 62
    d.line([(sc(cx), sc(body_top)), (sc(cx), sc(body_bottom))], fill=ACTOR, width=3 * S)
    d.line([(sc(cx - 40), sc(body_top + 18)), (sc(cx + 40), sc(body_top + 18))],
           fill=ACTOR, width=3 * S)
    d.line([(sc(cx), sc(body_bottom)), (sc(cx - 32), sc(body_bottom + 48))], fill=ACTOR, width=3 * S)
    d.line([(sc(cx), sc(body_bottom)), (sc(cx + 32), sc(body_bottom + 48))], fill=ACTOR, width=3 * S)
    ty = body_bottom + 78
    if stereotype:
        text_center(cx, ty, stereotype, F_STEREO, MUTED)
        ty += 30
    text_center(cx, ty, name, F_ACTOR, ACTOR)


# ---------- 标题 ----------
text_center(W / 2, 52, "Linux 服务器安全监控与审计平台 · 日志安全审计模块用例图", F_MAIN, TITLE)
text_center(W / 2, 104, "UML Use Case Diagram  ·  <<include>> 必选包含   <<extend>> 条件扩展   泛化（继承）",
            F_SUB, SUBTITLE)

# ---------- 系统边界 ----------
BX1, BY1, BX2, BY2 = 290, 150, 2040, 1550
d.rounded_rectangle([sc(BX1), sc(BY1), sc(BX2), sc(BY2)], radius=18 * S,
                    fill=BOUND_FILL, outline=BOUND_LINE, width=2 * S)
d.text((sc(BX1 + 28), sc(BY1 + 22)), "系统边界：日志安全审计模块", font=F_LEGEND, fill="#33507A")

# ---------- 参与者 ----------
draw_actor(140, 610, "安全审计员")
draw_actor(2210, 300, "系统管理员")
draw_actor(2210, 990, "定时校验任务", "«system»")

# ---------- 用例 ----------
UC_W, UC_H = 360, 92
RX, RY = UC_W / 2, UC_H / 2
usecases = {
    "view":   (700, 360, "查看日志篡改告警"),
    "hash":   (1240, 360, "展示哈希指纹详情"),
    "block":  (700, 700, "一键阻断攻击源IP"),
    "oplog":  (1240, 700, "记录阻断操作日志"),
    "report": (760, 1020, "生成审计报表"),
    "pdf":    (560, 1270, "导出 PDF"),
    "xls":    (980, 1270, "导出 Excel"),
    "base":   (1720, 300, "初始化哈希基线"),
    "rule":   (1720, 480, "配置告警规则"),
    "auto":   (1720, 760, "自动校验日志完整性"),
    "calc":   (1240, 1000, "计算哈希指纹"),
    "notify": (1720, 1200, "推送篡改告警通知"),
}


def draw_uc(cx, cy, title):
    d.ellipse([sc(cx - RX), sc(cy - RY), sc(cx + RX), sc(cy + RY)],
              fill=UC_FILL, outline=UC_LINE, width=3 * S)
    text_center(cx, cy, title, F_UC, TEXT)


# ---------- 关联（先画线，后画用例，线条被用例遮挡更干净） ----------
actor_auditor = (140, 690)
actor_admin = (2210, 380)
actor_sched = (2210, 1070)


def associate(actor, uc_key):
    ax, ay = actor
    cx, cy, _ = usecases[uc_key]
    ex, ey = ellipse_edge(cx, cy, RX, RY, ax, ay)
    d.line([(sc(ax), sc(ay)), (sc(ex), sc(ey))], fill=ACTOR, width=2 * S)


for k in ("view", "block", "report"):
    associate(actor_auditor, k)
associate(actor_admin, "base")
associate(actor_admin, "rule")
associate(actor_sched, "auto")

# ---------- 包含关系 ----------
def include(src, dst):
    sx, sy, _ = usecases[src]
    tx, ty, _ = usecases[dst]
    p1 = ellipse_edge(sx, sy, RX, RY, tx, ty)
    p2 = ellipse_edge(tx, ty, RX, RY, sx, sy)
    dashed_line(p1, p2)
    open_arrow(p2, p1)
    mx, my = (p1[0] + p2[0]) / 2, (p1[1] + p2[1]) / 2
    return mx, my


include("view", "hash")
include("block", "oplog")
include("auto", "calc")
label(970, 330, "«include»")
label(970, 670, "«include»")
label(1490, 860, "«include»")

# ---------- 扩展关系 ----------
def extend(ext, base):
    ex, ey, _ = usecases[ext]
    bx, by, _ = usecases[base]
    p1 = ellipse_edge(ex, ey, RX, RY, bx, by)
    p2 = ellipse_edge(bx, by, RX, RY, ex, ey)
    dashed_line(p1, p2)
    open_arrow(p2, p1)


extend("block", "view")
extend("notify", "auto")
label(722, 525, "«extend»", anchor="lm")
d.text((sc(722), sc(556)), "扩展点：确认持续攻击", font=F_SMALL, fill=MUTED, anchor="lm")
label(1742, 1000, "«extend»", anchor="lm")
d.text((sc(1742), sc(1031)), "条件：哈希指纹不一致", font=F_SMALL, fill=MUTED, anchor="lm")

# ---------- 泛化关系 ----------
def generalize(child, parent, parent_anchor):
    """子用例泛化到父用例；parent_anchor 为父用例边界上的独立落点，避免箭头重叠。"""
    cx, cy, _ = usecases[child]
    px, py, _ = usecases[parent]
    ax, ay = parent_anchor
    p1 = ellipse_edge(cx, cy, RX, RY, ax, ay)
    d.line([(sc(p1[0]), sc(p1[1])), (sc(ax), sc(ay))], fill=UC_LINE, width=2 * S)
    hollow_triangle((ax, ay), p1)


generalize("pdf", "report", ellipse_edge(760, 1020, 180, 46, 560, 1270))
generalize("xls", "report", ellipse_edge(760, 1020, 180, 46, 980, 1270))

# ---------- 用例图形与文字 ----------
for key, (cx, cy, title) in usecases.items():
    draw_uc(cx, cy, title)

# ---------- 图例 ----------
LX, LY = 330, 1410
d.rounded_rectangle([sc(LX), sc(LY), sc(LX + 520), sc(LY + 110)], radius=10 * S,
                    fill="#FFFFFF", outline="#D5DFEC", width=2 * S)
d.text((sc(LX + 20), sc(LY + 14)), "图例", font=F_LEGEND, fill="#33507A")
d.line([(sc(LX + 22), sc(LY + 48)), (sc(LX + 82), sc(LY + 48))], fill=ACTOR, width=2 * S)
d.text((sc(LX + 96), sc(LY + 48)), "关联", font=F_LEGEND, fill=TEXT, anchor="lm")
dashed_line((LX + 22, LY + 78), (LX + 82, LY + 78))
open_arrow((LX + 82, LY + 78), (LX + 22, LY + 78), size=14)
d.text((sc(LX + 96), sc(LY + 78)), "包含 / 扩展", font=F_LEGEND, fill=TEXT, anchor="lm")
d.line([(sc(LX + 300), sc(LY + 48)), (sc(LX + 360), sc(LY + 48))], fill=UC_LINE, width=2 * S)
hollow_triangle((LX + 360, LY + 48), (LX + 300, LY + 48), size=11)
d.text((sc(LX + 372), sc(LY + 48)), "泛化", font=F_LEGEND, fill=TEXT, anchor="lm")
d.text((sc(LX + 300), sc(LY + 78)), "虚线箭头：依赖", font=F_SMALL, fill=MUTED, anchor="lm")

# 图注由文档（Word）统一添加，导出图片不重复绘制

# ---------- 输出 ----------
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "CoreModule.png")
img = img.resize((W, H), Image.LANCZOS)
img.save(out, "PNG", optimize=True)
print("saved", out, img.size)

