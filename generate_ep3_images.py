"""Generate three PNG figures for the Episode 3 blog post."""

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import matplotlib.patches as mpatches
from matplotlib.patches import FancyBboxPatch
import os

OUT_DIR = os.path.dirname(os.path.abspath(__file__))

# Palette
BG          = "#FFFFFF"
PANEL_BG    = "#F7F8FA"
ORACLE_RED  = "#C0392B"
ORACLE_LITE = "#FADBD8"
SPRING_GRN  = "#4A7C3F"
SPRING_LITE = "#D5E8D4"
BLUE        = "#2471A3"
BLUE_LITE   = "#D6EAF8"
AMBER       = "#B7770D"
AMBER_LITE  = "#FEF9E7"
AMBER_MED   = "#F9E79F"
GREEN_OK    = "#1E8449"
GREEN_LITE  = "#D5F5E3"
RED_FAIL    = "#C0392B"
GRAY_BOX    = "#ECF0F1"
GRAY_BORDER = "#95A5A6"
DARK_TEXT   = "#2C3E50"
MID_TEXT    = "#5D6D7E"
WHITE       = "#FFFFFF"


def set_style(fig):
    fig.patch.set_facecolor(BG)


def rounded_box(ax, x, y, w, h, text, facecolor, edgecolor,
                fontsize=11, textcolor=DARK_TEXT, bold=False,
                subtext=None, subsize=9):
    ax.add_patch(FancyBboxPatch((x, y), w, h,
                                 boxstyle="round,pad=0.02",
                                 facecolor=facecolor, edgecolor=edgecolor,
                                 linewidth=1.4, zorder=3))
    weight = "bold" if bold else "normal"
    ty = y + h / 2 + (0.10 if subtext else 0)
    ax.text(x + w / 2, ty, text,
            ha="center", va="center", fontsize=fontsize,
            color=textcolor, fontweight=weight, zorder=4)
    if subtext:
        ax.text(x + w / 2, y + h / 2 - 0.14, subtext,
                ha="center", va="center", fontsize=subsize,
                color=MID_TEXT, zorder=4)


def varrow(ax, x, y1, y2, color=MID_TEXT, lw=1.6, label=None, label_dx=0.16):
    """Vertical arrow from (x,y1) down to (x,y2)."""
    ax.annotate("", xy=(x, y2), xytext=(x, y1),
                arrowprops=dict(arrowstyle="-|>", color=color,
                                lw=lw, mutation_scale=13), zorder=3)
    if label:
        ax.text(x + label_dx, (y1 + y2) / 2, label,
                fontsize=8, color=MID_TEXT, va="center")


def harrow(ax, x1, x2, y, color=MID_TEXT, lw=1.6, label=None, label_dy=0.14):
    """Horizontal arrow from (x1,y) to (x2,y)."""
    ax.annotate("", xy=(x2, y), xytext=(x1, y),
                arrowprops=dict(arrowstyle="-|>", color=color,
                                lw=lw, mutation_scale=13), zorder=3)
    if label:
        ax.text((x1 + x2) / 2, y + label_dy, label,
                fontsize=8.5, color=color, ha="center", va="bottom",
                fontweight="bold")


def bidir_h(ax, x1, x2, y, color=BLUE, lw=1.2, label=None, label_dy=0.14):
    """Horizontal bidirectional arrow."""
    ax.annotate("", xy=(x2, y), xytext=(x1, y),
                arrowprops=dict(arrowstyle="<->", color=color,
                                lw=lw, mutation_scale=10), zorder=3)
    if label:
        ax.text((x1 + x2) / 2, y + label_dy, label,
                fontsize=7.5, color=color, ha="center", va="bottom", style="italic")


def bidir_v(ax, x, y1, y2, color=ORACLE_RED, lw=1.4, label=None, label_dx=0.16):
    """Vertical bidirectional arrow."""
    ax.annotate("", xy=(x, y2), xytext=(x, y1),
                arrowprops=dict(arrowstyle="<->", color=color,
                                lw=lw, mutation_scale=11), zorder=3)
    if label:
        ax.text(x + label_dx, (y1 + y2) / 2, label,
                fontsize=7.5, color=color, va="center", style="italic")


# =============================================================================
# Figure 1 — Full request flow including tool-call loop
# =============================================================================
def fig1():
    fig, ax = plt.subplots(figsize=(14, 12))
    set_style(fig)
    ax.set_facecolor(BG)
    ax.set_xlim(0, 14)
    ax.set_ylim(0, 12)
    ax.axis("off")
    fig.suptitle("Episode 3 request flow — including the tool-call loop",
                 fontsize=13, fontweight="bold", color=DARK_TEXT, y=0.995)

    # ── Layout constants ──────────────────────────────────────────────────────
    bw   = 3.5    # standard box width
    bh   = 0.68   # standard box height
    bh_m = 1.20   # taller height for model + AgentTools (space for two arrows + labels)

    cx  = 3.2           # spine centre
    lx  = cx - bw / 2  # = 1.45
    rx  = cx + bw / 2  # = 4.95  (right edge of spine boxes)

    # Side annotation boxes: generous gap so label text fits in the gap
    gap  = 1.20
    sa_x = rx + gap     # = 6.15
    sa_w = 2.2
    sa_h = 0.58

    # Tool column starts at same x as side annotations
    tc_x  = sa_x        # = 6.15
    tc_w  = 5.2
    tc_cx = tc_x + tc_w / 2   # = 8.75

    # Vertical positions (top to bottom)
    y_req   = 10.8
    y_mem   =  9.2
    y_qa    =  7.6
    y_model =  5.7    # model + AgentTools (bh_m=1.2 tall)
    y_ora_b =  3.7    # Oracle business tables
    y_resp  =  2.0

    # ── Incoming request ──────────────────────────────────────────────────────
    rounded_box(ax, lx, y_req, bw, bh, "Incoming request",
                GRAY_BOX, GRAY_BORDER, bold=True)
    varrow(ax, cx, y_req, y_mem + bh + 0.04, label="request in")

    # ── Memory advisor ────────────────────────────────────────────────────────
    rounded_box(ax, lx, y_mem, bw, bh, "MessageChatMemoryAdvisor",
                BLUE_LITE, BLUE, bold=True, textcolor=BLUE,
                subtext="prepend conversation history")
    rounded_box(ax, sa_x, y_mem + (bh - sa_h) / 2, sa_w, sa_h,
                "SPRING_AI_\nCHAT_MEMORY", ORACLE_LITE, ORACLE_RED,
                fontsize=7.5, textcolor=ORACLE_RED)
    # Arrow + label above the arrow
    bidir_h(ax, rx, sa_x, y_mem + bh / 2, color=BLUE)
    ax.text((rx + sa_x) / 2, y_mem + bh / 2 + 0.13,
            "load / save", fontsize=7.5, color=BLUE,
            ha="center", va="bottom", style="italic")

    varrow(ax, cx, y_mem, y_qa + bh + 0.04, label="enriched request")

    # ── QA advisor ────────────────────────────────────────────────────────────
    rounded_box(ax, lx, y_qa, bw, bh, "QuestionAnswerAdvisor",
                SPRING_LITE, SPRING_GRN, bold=True, textcolor=SPRING_GRN,
                subtext="append top-3 policy docs")
    rounded_box(ax, sa_x, y_qa + (bh - sa_h) / 2, sa_w, sa_h,
                "Oracle\nVector Store", ORACLE_LITE, ORACLE_RED,
                fontsize=8, textcolor=ORACLE_RED)
    bidir_h(ax, rx, sa_x, y_qa + bh / 2, color=ORACLE_RED)
    ax.text((rx + sa_x) / 2, y_qa + bh / 2 + 0.13,
            "similarity search", fontsize=7.5, color=ORACLE_RED,
            ha="center", va="bottom", style="italic")

    varrow(ax, cx, y_qa, y_model + bh_m + 0.04, label="full context")

    # ── Model box (taller) ────────────────────────────────────────────────────
    rounded_box(ax, lx, y_model, bw, bh_m, "OpenAI — gpt-4o-mini",
                GRAY_BOX, GRAY_BORDER, bold=True,
                subtext='decides: "I should call initiateReturn"')

    # ── AgentTools box (same y and height as model) ───────────────────────────
    rounded_box(ax, tc_x, y_model, tc_w, bh_m, "AgentTools",
                AMBER_LITE, AMBER, bold=True, textcolor=AMBER,
                subtext="lookupOrderStatus  /  initiateReturn  /  createSupportTicket",
                subsize=8.5)

    # Two clearly separated horizontal arrows between model and AgentTools.
    # "tool request" runs at 75% of box height (upper); label sits above it.
    # "tool result"  runs at 28% of box height (lower); label sits below it.
    # Arrows span from rx to tc_x (gap = 1.20 units — plenty of room for labels)
    req_y = y_model + bh_m * 0.76   # upper 76 % — label sits above, clear of box top
    res_y = y_model + bh_m * 0.26   # lower 26 % — label sits below, clear of box bottom

    harrow(ax, rx, tc_x, req_y, color=AMBER, lw=1.7)
    ax.text((rx + tc_x) / 2, req_y + 0.13,
            "tool request", fontsize=9, color=AMBER,
            ha="center", va="bottom", fontweight="bold")

    harrow(ax, tc_x, rx, res_y, color=GREEN_OK, lw=1.7)
    ax.text((rx + tc_x) / 2, res_y - 0.14,
            "tool result", fontsize=9, color=GREEN_OK,
            ha="center", va="top", fontweight="bold")

    # ── Oracle business tables (below AgentTools) ─────────────────────────────
    rounded_box(ax, tc_x, y_ora_b, tc_w, bh, "Oracle — business tables",
                ORACLE_LITE, ORACLE_RED, bold=True, textcolor=ORACLE_RED,
                subtext="CUSTOMER_ORDER          SUPPORT_TICKET")
    bidir_v(ax, tc_cx, y_model, y_ora_b + bh + 0.04, color=ORACLE_RED)
    ax.text(tc_cx + 0.20, (y_model + y_ora_b + bh) / 2,
            "read / write", fontsize=8, color=ORACLE_RED,
            va="center", style="italic")

    # ── Response ──────────────────────────────────────────────────────────────
    varrow(ax, cx, y_model, y_resp + bh + 0.04, label="response out")
    rounded_box(ax, lx, y_resp, bw, bh, "Response returned to caller",
                GRAY_BOX, GRAY_BORDER, bold=True)

    # ── Legend ────────────────────────────────────────────────────────────────
    legend_items = [
        (0.5,  BLUE,      "Chat memory"),
        (3.2,  SPRING_GRN,"RAG retrieval"),
        (5.9,  AMBER,     "Tool call"),
        (8.4,  GREEN_OK,  "Tool result"),
        (10.9, ORACLE_RED, "Oracle"),
    ]
    leg_y = 1.8
    for x_off, clr, lbl in legend_items:
        ax.plot([x_off, x_off + 0.55], [leg_y, leg_y], color=clr, lw=2.5)
        ax.text(x_off + 0.72, leg_y, lbl, fontsize=9, color=MID_TEXT, va="center")

    ax.text(7.0, 1.15,
            "The model decides which tool to call. "
            "The backend decides whether the action is allowed.",
            ha="center", fontsize=9, color=MID_TEXT, style="italic")

    plt.tight_layout()
    path = os.path.join(OUT_DIR, "ep3-fig1-tool-call-flow.png")
    plt.savefig(path, dpi=144, bbox_inches="tight", facecolor=BG)
    plt.close()
    print(f"Saved {path}")


# =============================================================================
# Figure 2 — Return validation decision tree
# =============================================================================
def fig2():
    fig, ax = plt.subplots(figsize=(9, 8.5))
    set_style(fig)
    ax.set_facecolor(BG)
    ax.set_xlim(0, 9)
    ax.set_ylim(0, 8.5)
    ax.axis("off")
    fig.suptitle("initiateReturn — backend validation chain",
                 fontsize=13, fontweight="bold", color=DARK_TEXT, y=0.99)

    dw, dh = 3.2, 0.62
    cx = 3.5
    lx = cx - dw / 2
    ew, eh = 3.0, 0.55
    ex = cx + dw / 2 + 0.3

    ys = [7.5, 6.2, 4.9, 3.6]
    labels = [
        "Order exists in Oracle?",
        "Status is DELIVERED?",
        "Within 30-day return window?",
        "Return not already initiated?",
    ]
    fail_msgs = [
        "Order not found — return cannot\nbe initiated",
        "Order not yet delivered — not\neligible for return",
        "Outside 30-day return window",
        "Return already initiated for\nthis order",
    ]

    for i, (y, lbl, fail) in enumerate(zip(ys, labels, fail_msgs)):
        rounded_box(ax, lx, y, dw, dh, lbl,
                    AMBER_MED, AMBER, fontsize=10, textcolor=DARK_TEXT, bold=True)
        harrow(ax, lx + dw, ex, y + dh / 2, color=RED_FAIL, lw=1.4)
        ax.text((lx + dw + ex) / 2, y + dh / 2 + 0.10,
                "No", fontsize=8.5, color=RED_FAIL, ha="center", fontweight="bold")
        rounded_box(ax, ex, y + (dh - eh) / 2, ew, eh,
                    fail, ORACLE_LITE, RED_FAIL, fontsize=8.5, textcolor=RED_FAIL)
        if i < len(ys) - 1:
            varrow(ax, cx, y, ys[i + 1] + dh + 0.03, color=GREEN_OK, lw=1.5)
            ax.text(cx + 0.18, (y + ys[i + 1] + dh) / 2,
                    "Yes", fontsize=8.5, color=GREEN_OK, va="center", fontweight="bold")

    success_y = 2.1
    varrow(ax, cx, ys[-1], success_y + dh + 0.03, color=GREEN_OK, lw=1.5)
    ax.text(cx + 0.18, (ys[-1] + success_y + dh) / 2,
            "Yes", fontsize=8.5, color=GREEN_OK, va="center", fontweight="bold")

    rounded_box(ax, lx, success_y, dw, dh,
                "markPreparingReturn()\ncustomerOrderRepository.save()",
                GREEN_LITE, GREEN_OK, fontsize=9, textcolor=GREEN_OK, bold=True)

    harrow(ax, lx + dw, ex, success_y + dh / 2, color=GREEN_OK, lw=1.4)
    rounded_box(ax, ex, success_y + (dh - eh) / 2, ew, eh,
                "Return initiated — status now\nPREPARING_RETURN",
                GREEN_LITE, GREEN_OK, fontsize=8.5, textcolor=GREEN_OK)

    ax.text(cx, 1.4,
            "Every failure path exits before save(). Only the final path writes to Oracle.",
            ha="center", fontsize=8.5, color=MID_TEXT, style="italic")
    ax.text(cx, 1.05,
            "The model cannot bypass these checks by rephrasing the request.",
            ha="center", fontsize=8.5, color=MID_TEXT, style="italic")

    plt.tight_layout()
    path = os.path.join(OUT_DIR, "ep3-fig2-return-validation.png")
    plt.savefig(path, dpi=144, bbox_inches="tight", facecolor=BG)
    plt.close()
    print(f"Saved {path}")


# =============================================================================
# Figure 3 — Oracle state after demo
# =============================================================================
def fig3():
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(13, 5.2))
    set_style(fig)
    fig.suptitle("Oracle state after the demo — what actually changed",
                 fontsize=13, fontweight="bold", color=DARK_TEXT, y=1.01)

    # ── Left: CUSTOMER_ORDER ──────────────────────────────────────────────────
    ax1.set_facecolor(PANEL_BG)
    ax1.set_xlim(0, 7)
    ax1.set_ylim(0, 5.2)
    ax1.axis("off")

    ax1.add_patch(FancyBboxPatch((0, 4.75), 7, 0.42, boxstyle="round,pad=0.0",
                                  facecolor=DARK_TEXT, edgecolor="none", zorder=2))
    ax1.text(3.5, 4.96, "CUSTOMER_ORDER", ha="center", va="center",
             fontsize=11, color=WHITE, fontweight="bold", zorder=3)

    cols1   = ["ORDER_ID", "PRODUCT", "STATUS"]
    widths1 = [1.6, 3.0, 2.4]
    col_x1  = [0.0]
    for w in widths1[:-1]:
        col_x1.append(col_x1[-1] + w)

    hdr_y1, hdr_h = 4.18, 0.40
    ax1.add_patch(FancyBboxPatch((0, hdr_y1), sum(widths1), hdr_h,
                                  boxstyle="round,pad=0.0",
                                  facecolor="#4A5568", edgecolor="none", zorder=2))
    for c, cx_, w in zip(cols1, col_x1, widths1):
        ax1.text(cx_ + w / 2, hdr_y1 + hdr_h / 2, c,
                 ha="center", va="center", fontsize=9, color=WHITE,
                 fontweight="bold", zorder=3)

    orders = [
        ("ORD-1001", "Wireless Earbuds",    "PREPARING_RETURN", True),
        ("ORD-1002", "Mechanical Keyboard",  "SHIPPED",          False),
        ("ORD-1003", "USB-C Dock",           "DELIVERED",        False),
        ("ORD-1004", "4K Monitor",           "PROCESSING",       False),
    ]
    row_h1 = 0.52
    for ri, (oid, prod, status, highlight) in enumerate(orders):
        ry = hdr_y1 - (ri + 1) * row_h1
        bg   = GREEN_LITE if highlight else GRAY_BOX
        ax1.add_patch(FancyBboxPatch((0, ry), sum(widths1), row_h1,
                                      boxstyle="round,pad=0.0",
                                      facecolor=bg, edgecolor=GRAY_BORDER,
                                      linewidth=0.6, zorder=2))
        for ci, (val, cx_, w) in enumerate(zip([oid, prod, status], col_x1, widths1)):
            clr = GREEN_OK if highlight and ci == 2 else DARK_TEXT
            fw  = "bold"   if highlight and ci == 2 else "normal"
            ax1.text(cx_ + w / 2, ry + row_h1 / 2, val,
                     ha="center", va="center", fontsize=9,
                     color=clr, fontweight=fw, zorder=3)
        if highlight:
            ax1.annotate("", xy=(0, ry + row_h1 / 2), xytext=(-0.5, ry + row_h1 / 2),
                         arrowprops=dict(arrowstyle="-|>", color=GREEN_OK, lw=1.5,
                                         mutation_scale=11), zorder=4)
            ax1.text(-0.55, ry + row_h1 / 2, "updated\nby tool",
                     fontsize=7.5, color=GREEN_OK, ha="right", va="center")

    ax1.text(3.5, hdr_y1 - 4 * row_h1 - 0.32,
             "Status updated by initiateReturn tool call",
             ha="center", fontsize=8.5, color=GREEN_OK, style="italic")

    # ── Right: SUPPORT_TICKET ─────────────────────────────────────────────────
    ax2.set_facecolor(PANEL_BG)
    ax2.set_xlim(0, 7)
    ax2.set_ylim(0, 5.2)
    ax2.axis("off")

    ax2.add_patch(FancyBboxPatch((0, 4.75), 7, 0.42, boxstyle="round,pad=0.0",
                                  facecolor=DARK_TEXT, edgecolor="none", zorder=2))
    ax2.text(3.5, 4.96, "SUPPORT_TICKET", ha="center", va="center",
             fontsize=11, color=WHITE, fontweight="bold", zorder=3)

    cols2   = ["TICKET_ID", "ORDER_ID", "PRIORITY", "STATUS"]
    widths2 = [1.3, 1.6, 1.5, 1.3]
    total2  = sum(widths2)
    pad     = (7.0 - total2) / 2
    col_x2  = [pad]
    for w in widths2[:-1]:
        col_x2.append(col_x2[-1] + w)

    ax2.add_patch(FancyBboxPatch((0, hdr_y1), 7, hdr_h,
                                  boxstyle="round,pad=0.0",
                                  facecolor="#4A5568", edgecolor="none", zorder=2))
    for c, cx_, w in zip(cols2, col_x2, widths2):
        ax2.text(cx_ + w / 2, hdr_y1 + hdr_h / 2, c,
                 ha="center", va="center", fontsize=9, color=WHITE,
                 fontweight="bold", zorder=3)

    tr_y = hdr_y1 - row_h1
    ax2.add_patch(FancyBboxPatch((0, tr_y), 7, row_h1,
                                  boxstyle="round,pad=0.0",
                                  facecolor=BLUE_LITE, edgecolor=BLUE,
                                  linewidth=0.8, zorder=2))
    for ci, (val, cx_, w) in enumerate(zip(["1", "ORD-1002", "HIGH", "OPEN"],
                                            col_x2, widths2)):
        clr = BLUE if ci in (2, 3) else DARK_TEXT
        fw  = "bold" if ci in (2, 3) else "normal"
        ax2.text(cx_ + w / 2, tr_y + row_h1 / 2, val,
                 ha="center", va="center", fontsize=9.5,
                 color=clr, fontweight=fw, zorder=3)

    ax2.annotate("", xy=(0, tr_y + row_h1 / 2), xytext=(-0.5, tr_y + row_h1 / 2),
                 arrowprops=dict(arrowstyle="-|>", color=BLUE, lw=1.5,
                                 mutation_scale=11), zorder=4)
    ax2.text(-0.55, tr_y + row_h1 / 2, "inserted\nby tool",
             fontsize=7.5, color=BLUE, ha="right", va="center")

    for ri in range(1, 3):
        ry2 = hdr_y1 - (ri + 1) * row_h1
        ax2.add_patch(FancyBboxPatch((0, ry2), 7, row_h1,
                                      boxstyle="round,pad=0.0",
                                      facecolor=GRAY_BOX, edgecolor=GRAY_BORDER,
                                      linewidth=0.4, alpha=0.4, zorder=2))

    ax2.text(3.5, hdr_y1 - 4 * row_h1 - 0.32,
             "Row inserted by createSupportTicket tool call",
             ha="center", fontsize=8.5, color=BLUE, style="italic")

    plt.tight_layout(rect=[0, 0, 1, 0.97])
    path = os.path.join(OUT_DIR, "ep3-fig3-oracle-state.png")
    plt.savefig(path, dpi=144, bbox_inches="tight", facecolor=BG)
    plt.close()
    print(f"Saved {path}")


# =============================================================================
if __name__ == "__main__":
    fig1()
    fig2()
    fig3()
    print("All done.")
