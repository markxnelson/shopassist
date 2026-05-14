"""Generate four PNG figures for the Episode 2 blog post."""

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
    box = FancyBboxPatch((x, y), w, h,
                         boxstyle="round,pad=0.02",
                         facecolor=facecolor, edgecolor=edgecolor,
                         linewidth=1.4, zorder=3)
    ax.add_patch(box)
    weight = "bold" if bold else "normal"
    ty = y + h / 2 + (0.10 if subtext else 0)
    ax.text(x + w / 2, ty, text,
            ha="center", va="center", fontsize=fontsize,
            color=textcolor, fontweight=weight, zorder=4)
    if subtext:
        ax.text(x + w / 2, y + h / 2 - 0.14, subtext,
                ha="center", va="center", fontsize=subsize,
                color=MID_TEXT, zorder=4)


def arrow(ax, x1, y1, x2, y2, color=MID_TEXT, lw=1.6):
    ax.annotate("", xy=(x2, y2), xytext=(x1, y1),
                arrowprops=dict(arrowstyle="-|>", color=color,
                                lw=lw, mutation_scale=13),
                zorder=3)


def bidir_arrow(ax, x1, y1, x2, y2, color=BLUE, lw=1.2):
    ax.annotate("", xy=(x2, y2), xytext=(x1, y1),
                arrowprops=dict(arrowstyle="<->", color=color,
                                lw=lw, mutation_scale=10),
                zorder=3)


# =============================================================================
# Figure 1 -- EP1 vs EP2 side by side
# =============================================================================
def fig1():
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(14, 9.2))
    set_style(fig)
    fig.suptitle("Episode 1 vs Episode 2 — what changes",
                 fontsize=14, fontweight="bold", color=DARK_TEXT, y=0.995)

    bh = 0.60   # box height
    bw = 2.65   # box width

    # -------------------------------------------------------------------------
    # LEFT panel: Episode 1 stateless
    # -------------------------------------------------------------------------
    ax1.set_facecolor(PANEL_BG)
    ax1.set_xlim(0, 4)
    ax1.set_ylim(0, 9.8)
    ax1.axis("off")

    cx1 = 2.0
    lx1 = cx1 - bw / 2

    # Title bar
    ax1.add_patch(FancyBboxPatch((0, 9.15), 4, 0.58, boxstyle="round,pad=0.0",
                                  facecolor=GRAY_BORDER, edgecolor="none", zorder=2))
    ax1.text(cx1, 9.44, "Episode 1 — stateless",
             ha="center", va="center", fontsize=12,
             color=WHITE, fontweight="bold", zorder=3)

    # Boxes (top to bottom)
    y_user  = 8.20
    y_qa    = 6.78
    y_oravs = 5.36
    y_oai   = 3.94
    y_resp  = 2.52

    rounded_box(ax1, lx1, y_user,  bw, bh, "User request",         GRAY_BOX,    GRAY_BORDER, bold=True)
    arrow(ax1, cx1, y_user,  cx1, y_qa + bh + 0.03)

    rounded_box(ax1, lx1, y_qa,    bw, bh, "QuestionAnswerAdvisor", SPRING_LITE, SPRING_GRN,
                textcolor=SPRING_GRN, bold=True, subtext="similarity search")
    arrow(ax1, cx1, y_qa,    cx1, y_oravs + bh + 0.03)

    rounded_box(ax1, lx1, y_oravs, bw, bh, "Oracle Vector Store",   ORACLE_LITE, ORACLE_RED,
                textcolor=ORACLE_RED, bold=True, subtext="policy documents")

    # Dashed return arrow on left side: Oracle -> QA advisor
    ax1.annotate("", xy=(lx1 - 0.10, y_qa + 0.22),
                 xytext=(lx1 - 0.10, y_oravs + 0.38),
                 arrowprops=dict(arrowstyle="-|>", color=ORACLE_RED, lw=1.1,
                                 mutation_scale=10, linestyle="dashed"), zorder=3)
    ax1.text(lx1 - 0.42, (y_qa + y_oravs) / 2 + 0.30,
             "top-3\ndocs", fontsize=7.5, color=ORACLE_RED, ha="center")

    arrow(ax1, cx1, y_oravs, cx1, y_oai + bh + 0.03)
    rounded_box(ax1, lx1, y_oai,   bw, bh, "OpenAI — gpt-4o-mini",  BLUE_LITE,   BLUE,
                subtext="generate response")
    arrow(ax1, cx1, y_oai,   cx1, y_resp + bh + 0.03)
    rounded_box(ax1, lx1, y_resp,  bw, bh, "Response",                 GRAY_BOX,    GRAY_BORDER, bold=True)

    ax1.text(cx1, 2.02, "No state persisted between requests",
             ha="center", fontsize=9, color=ORACLE_RED, style="italic")
    ax1.text(cx1, 1.65, "Every request starts from zero",
             ha="center", fontsize=8.5, color=MID_TEXT)

    # -------------------------------------------------------------------------
    # RIGHT panel: Episode 2 stateful (extra Memory Advisor step)
    # -------------------------------------------------------------------------
    ax2.set_facecolor(PANEL_BG)
    ax2.set_xlim(0, 5.2)
    ax2.set_ylim(0, 9.8)
    ax2.axis("off")

    cx2 = 2.0
    lx2 = cx2 - bw / 2

    ax2.add_patch(FancyBboxPatch((0, 9.15), 5.2, 0.58, boxstyle="round,pad=0.0",
                                  facecolor=BLUE, edgecolor="none", zorder=2))
    ax2.text(cx2, 9.44, "Episode 2 — stateful",
             ha="center", va="center", fontsize=12,
             color=WHITE, fontweight="bold", zorder=3)

    # Six rows now (memory advisor inserted between user and QA)
    z_user  = 8.20
    z_mem   = 6.78   # NEW
    z_qa    = 5.36
    z_oravs = 3.94
    z_oai   = 2.52
    z_resp  = 1.10

    rounded_box(ax2, lx2, z_user, bw, bh, "User request",              GRAY_BOX,    GRAY_BORDER, bold=True)
    arrow(ax2, cx2, z_user, cx2, z_mem + bh + 0.03)

    # Memory advisor -- highlighted as new addition
    rounded_box(ax2, lx2, z_mem,  bw, bh, "MessageChatMemoryAdvisor",  BLUE_LITE,   BLUE,
                textcolor=BLUE, bold=True, subtext="load conversation history")
    # Side box: SPRING_AI_CHAT_MEMORY
    sx, sw, sh = lx2 + bw + 0.22, 1.35, 0.56
    rounded_box(ax2, sx, z_mem + (bh - sh) / 2, sw, sh,
                "SPRING_AI_\nCHAT_MEMORY", ORACLE_LITE, ORACLE_RED,
                fontsize=7.5, textcolor=ORACLE_RED)
    bidir_arrow(ax2, lx2 + bw, z_mem + bh / 2,
                sx, z_mem + bh / 2, color=BLUE)
    ax2.text(sx + sw / 2, z_mem + (bh - sh) / 2 - 0.18,
             "load / save", fontsize=7.5, color=BLUE, style="italic", ha="center")

    arrow(ax2, cx2, z_mem,  cx2, z_qa + bh + 0.03)

    rounded_box(ax2, lx2, z_qa,   bw, bh, "QuestionAnswerAdvisor",     SPRING_LITE, SPRING_GRN,
                textcolor=SPRING_GRN, bold=True, subtext="similarity search")
    arrow(ax2, cx2, z_qa,   cx2, z_oravs + bh + 0.03)

    rounded_box(ax2, lx2, z_oravs, bw, bh, "Oracle Vector Store",       ORACLE_LITE, ORACLE_RED,
                textcolor=ORACLE_RED, bold=True, subtext="policy documents")
    ax2.annotate("", xy=(lx2 - 0.10, z_qa + 0.22),
                 xytext=(lx2 - 0.10, z_oravs + 0.38),
                 arrowprops=dict(arrowstyle="-|>", color=ORACLE_RED, lw=1.1,
                                 mutation_scale=10, linestyle="dashed"), zorder=3)
    ax2.text(lx2 - 0.42, (z_qa + z_oravs) / 2 + 0.30,
             "top-3\ndocs", fontsize=7.5, color=ORACLE_RED, ha="center")

    arrow(ax2, cx2, z_oravs, cx2, z_oai + bh + 0.03)
    rounded_box(ax2, lx2, z_oai,  bw, bh, "OpenAI — gpt-4o-mini",  BLUE_LITE,   BLUE,
                subtext="generate response")
    arrow(ax2, cx2, z_oai,  cx2, z_resp + bh + 0.03)
    rounded_box(ax2, lx2, z_resp, bw, bh, "Response",                   GRAY_BOX,    GRAY_BORDER, bold=True)

    ax2.text(cx2, 0.68, "New exchange written to Oracle after response",
             ha="center", fontsize=8.5, color=BLUE, style="italic")
    ax2.text(cx2, 0.32, "Conversation state survives across requests",
             ha="center", fontsize=8.5, color=MID_TEXT)

    plt.tight_layout(rect=[0, 0, 1, 0.985])
    path = os.path.join(OUT_DIR, "fig1-ep1-vs-ep2.png")
    plt.savefig(path, dpi=144, bbox_inches="tight", facecolor=BG)
    plt.close()
    print(f"Saved {path}")


# =============================================================================
# Figure 2 -- Advisor chain
# =============================================================================
def fig2():
    fig, ax = plt.subplots(figsize=(8, 9))
    set_style(fig)
    ax.set_facecolor(BG)
    ax.set_xlim(0, 8)
    ax.set_ylim(0, 9)
    ax.axis("off")

    fig.suptitle("The advisor chain — request and response flow",
                 fontsize=13, fontweight="bold", color=DARK_TEXT, y=0.99)

    bw, bh, cx = 3.6, 0.72, 4.0
    lx = cx - bw / 2

    # Vertical positions
    y_req  = 8.0
    y_mem  = 6.7
    y_qa   = 5.2
    y_oai  = 3.7
    y_resp = 2.2

    rounded_box(ax, lx, y_req,  bw, bh, "Incoming request",           GRAY_BOX,    GRAY_BORDER, bold=True)
    arrow(ax, cx, y_req,  cx, y_mem + bh + 0.02)

    rounded_box(ax, lx, y_mem,  bw, bh, "MessageChatMemoryAdvisor",   BLUE_LITE,   BLUE,
                bold=True, textcolor=BLUE,
                subtext="prepend prior messages from Oracle", subsize=8.5)

    # Side: SPRING_AI_CHAT_MEMORY
    ox = lx - 2.1
    rounded_box(ax, ox, y_mem + 0.08, 1.85, 0.58,
                "SPRING_AI_\nCHAT_MEMORY", ORACLE_LITE, ORACLE_RED,
                fontsize=7.5, textcolor=ORACLE_RED)
    bidir_arrow(ax, lx, y_mem + 0.36, ox + 1.85, y_mem + 0.36, color=BLUE)
    ax.text(ox + 0.92, y_mem - 0.10, "load / save",
            fontsize=7.5, color=BLUE, style="italic", ha="center")

    arrow(ax, cx, y_mem,  cx, y_qa + bh + 0.02)

    rounded_box(ax, lx, y_qa,   bw, bh, "QuestionAnswerAdvisor",      SPRING_LITE, SPRING_GRN,
                bold=True, textcolor=SPRING_GRN,
                subtext="similarity search — append top-3 policy docs", subsize=8.5)

    # Side: Oracle Vector Store
    rounded_box(ax, ox, y_qa + 0.08, 1.85, 0.58,
                "Oracle\nVector Store", ORACLE_LITE, ORACLE_RED,
                fontsize=8, textcolor=ORACLE_RED)
    bidir_arrow(ax, lx, y_qa + 0.36, ox + 1.85, y_qa + 0.36, color=ORACLE_RED)
    ax.text(ox + 0.92, y_qa - 0.10, "similarity\nsearch",
            fontsize=7.5, color=ORACLE_RED, style="italic", ha="center")

    arrow(ax, cx, y_qa,   cx, y_oai + bh + 0.02)

    rounded_box(ax, lx, y_oai,  bw, bh, "OpenAI — gpt-4o-mini",  GRAY_BOX,    GRAY_BORDER,
                bold=True, subtext="history + retrieved docs + current message", subsize=8.5)
    arrow(ax, cx, y_oai,  cx, y_resp + bh + 0.02)

    rounded_box(ax, lx, y_resp, bw, bh, "Response returned to caller", GRAY_BOX,    GRAY_BORDER, bold=True)

    # Arrow labels
    for (ya, yb, lbl) in [
        (y_req,  y_mem, "request in"),
        (y_mem,  y_qa,  "enriched request"),
        (y_qa,   y_oai, "full context"),
        (y_oai,  y_resp,"response out"),
    ]:
        ax.text(cx + 0.20, (ya + yb + bh) / 2,
                lbl, fontsize=8, color=MID_TEXT, va="center")

    ax.text(cx, 1.58,
            "Advisors execute top-to-bottom on the request, bottom-to-top on the response.",
            ha="center", fontsize=8.5, color=MID_TEXT, style="italic")
    ax.text(cx, 1.22,
            "Memory advisor also writes the new exchange to Oracle after the model responds.",
            ha="center", fontsize=8.5, color=MID_TEXT, style="italic")

    plt.tight_layout()
    path = os.path.join(OUT_DIR, "fig2-advisor-chain.png")
    plt.savefig(path, dpi=144, bbox_inches="tight", facecolor=BG)
    plt.close()
    print(f"Saved {path}")


# =============================================================================
# Figure 3 -- SPRING_AI_CHAT_MEMORY table
# =============================================================================
def fig3():
    fig, ax = plt.subplots(figsize=(12, 4.8))
    set_style(fig)
    ax.set_facecolor(BG)
    ax.set_xlim(0, 12)
    ax.set_ylim(0, 4.8)
    ax.axis("off")

    fig.suptitle("SPRING_AI_CHAT_MEMORY — how conversation scoping works",
                 fontsize=13, fontweight="bold", color=DARK_TEXT, y=1.01)

    cols   = ["CONVERSATION_ID", "ROLE", "CONTENT", "CREATED_AT"]
    widths = [2.2, 1.1, 5.8, 2.0]
    col_x  = [0.3]
    for w in widths[:-1]:
        col_x.append(col_x[-1] + w)

    rows = [
        ("demo-1", "user",      "My name is Maya.",                        "2026-05-13 10:01:02", "d1"),
        ("demo-1", "assistant", "Nice to meet you, Maya! How can I help?", "2026-05-13 10:01:04", "d1"),
        ("demo-1", "user",      "What's my name?",                         "2026-05-13 10:02:11", "d1"),
        ("demo-1", "assistant", "Your name is Maya.",                      "2026-05-13 10:02:13", "d1"),
        ("demo-2", "user",      "What's my name?",                         "2026-05-13 10:03:05", "d2"),
    ]

    total_w = sum(widths)
    row_h   = 0.54
    hdr_y   = 3.85

    # Header
    ax.add_patch(FancyBboxPatch((col_x[0], hdr_y), total_w, row_h,
                                 boxstyle="round,pad=0.0",
                                 facecolor=DARK_TEXT, edgecolor="none", zorder=2))
    for i, (col, cx_) in enumerate(zip(cols, col_x)):
        ax.text(cx_ + widths[i] / 2, hdr_y + row_h / 2, col,
                ha="center", va="center", fontsize=9.5,
                color=WHITE, fontweight="bold", zorder=3)

    # Data rows
    for ri, (conv_id, role, content, ts, grp) in enumerate(rows):
        ry = hdr_y - (ri + 1) * row_h
        bg   = BLUE_LITE if grp == "d1" else GRAY_BOX
        edge = BLUE      if grp == "d1" else GRAY_BORDER
        ax.add_patch(FancyBboxPatch((col_x[0], ry), total_w, row_h,
                                     boxstyle="round,pad=0.0",
                                     facecolor=bg, edgecolor=GRAY_BORDER,
                                     linewidth=0.6, zorder=2))
        vals = [conv_id, role, content, ts]
        for ci, (val, cx_, w) in enumerate(zip(vals, col_x, widths)):
            clr = BLUE if grp == "d1" and ci == 0 else DARK_TEXT
            fw  = "bold" if ci == 0 else "normal"
            fs  = 9 if ci != 2 else 8.5
            display = val if len(val) < 52 else val[:49] + "…"
            ax.text(cx_ + w / 2, ry + row_h / 2, display,
                    ha="center", va="center", fontsize=fs,
                    color=clr, fontweight=fw, zorder=3)

    # demo-1 brace on left
    d1_top = hdr_y - row_h
    d1_bot = hdr_y - 4 * row_h
    lbx    = col_x[0] - 0.20
    ax.plot([lbx, lbx], [d1_bot, d1_top], color=BLUE, lw=2.0, zorder=3)
    ax.plot([lbx, lbx + 0.12], [d1_top, d1_top], color=BLUE, lw=2.0, zorder=3)
    ax.plot([lbx, lbx + 0.12], [d1_bot, d1_bot], color=BLUE, lw=2.0, zorder=3)
    ax.text(lbx - 0.09, (d1_top + d1_bot) / 2, "demo-1",
            fontsize=8.5, color=BLUE, fontweight="bold",
            ha="right", va="center", rotation=90)

    # demo-2 callout on right
    d2_y   = hdr_y - 5 * row_h
    rbx    = col_x[0] + total_w + 0.18
    ax.plot([rbx, rbx], [d2_y, d2_y + row_h], color=MID_TEXT, lw=1.2)
    note_y = d2_y + row_h / 2
    ax.text(rbx + 0.14, note_y + 0.13,
            "A request with X-Conversation-Id: demo-2",
            fontsize=8.5, color=MID_TEXT, va="center")
    ax.text(rbx + 0.14, note_y - 0.13,
            "only loads these rows — demo-1 history is invisible to it.",
            fontsize=8.5, color=MID_TEXT, va="center")

    ax.text(col_x[0] + total_w / 2, d2_y - 0.28,
            "Memory is key-based row filtering — not session magic.",
            ha="center", fontsize=8.5, color=MID_TEXT, style="italic")

    plt.tight_layout()
    path = os.path.join(OUT_DIR, "fig3-chat-memory-table.png")
    plt.savefig(path, dpi=144, bbox_inches="tight", facecolor=BG)
    plt.close()
    print(f"Saved {path}")


# =============================================================================
# Figure 4 -- Oracle cylinder, three kinds of data
# =============================================================================
def fig4():
    fig, ax = plt.subplots(figsize=(8, 6.2))
    set_style(fig)
    ax.set_facecolor(BG)
    ax.set_xlim(0, 8)
    ax.set_ylim(0, 6.2)
    ax.axis("off")

    fig.suptitle("One Oracle database — three kinds of state",
                 fontsize=13, fontweight="bold", color=DARK_TEXT, y=1.01)

    cl, cr   = 1.4, 6.8
    cw       = cr - cl
    cx_cyl   = (cl + cr) / 2
    body_bot = 0.9
    body_top = 5.3
    body_h   = body_top - body_bot
    ew, eh   = cw, 0.42   # ellipse width / height

    # Three bands (bottom to top order)
    band_ys  = [body_bot,
                body_bot + body_h / 3,
                body_bot + 2 * body_h / 3,
                body_top]

    # (facecolor, edgecolor, label, sublabel)
    bands = [
        (BLUE_LITE,   BLUE,       "Chat memory",       "SPRING_AI_CHAT_MEMORY"),
        (SPRING_LITE, SPRING_GRN, "Vector embeddings", "Oracle AI Vector Search"),
        (ORACLE_LITE, ORACLE_RED, "Relational data",   "CUSTOMER_ORDER"),
    ]

    # Draw rectangle bands
    for i, (fc, ec, lbl, sub) in enumerate(bands):
        y0, y1 = band_ys[i], band_ys[i + 1]
        h = y1 - y0
        ax.add_patch(plt.Rectangle((cl, y0), cw, h,
                                    facecolor=fc, edgecolor="none", zorder=2))
        if i > 0:
            ax.plot([cl, cr], [y0, y0], color=ec,
                    lw=1.0, linestyle="--", zorder=3, alpha=0.8)
        ty = y0 + h / 2
        ax.text(cx_cyl, ty + 0.12, lbl,
                ha="center", va="center", fontsize=11,
                color=ec, fontweight="bold", zorder=4)
        ax.text(cx_cyl, ty - 0.16, sub,
                ha="center", va="center", fontsize=9,
                color=MID_TEXT, style="italic", zorder=4)

    # Cylinder side edges
    ax.plot([cl, cl], [body_bot, body_top], color=GRAY_BORDER, lw=2.0, zorder=5)
    ax.plot([cr, cr], [body_bot, body_top], color=GRAY_BORDER, lw=2.0, zorder=5)

    # Bottom ellipse -- matches the bottom band colour (BLUE_LITE = chat memory)
    ax.add_patch(mpatches.Ellipse((cx_cyl, body_bot), ew, eh * 2,
                                   facecolor=BLUE_LITE, edgecolor=GRAY_BORDER,
                                   linewidth=2.0, zorder=6))

    # Top ellipse -- matches the top band colour (ORACLE_LITE = relational)
    ax.add_patch(mpatches.Ellipse((cx_cyl, body_top), ew, eh * 2,
                                   facecolor=ORACLE_LITE, edgecolor=GRAY_BORDER,
                                   linewidth=2.0, zorder=6))
    ax.text(cx_cyl, body_top, "Oracle Database",
            ha="center", va="center", fontsize=10.5,
            color=DARK_TEXT, fontweight="bold", zorder=7)

    # Spring Boot App box with arrows into each band
    app_x, app_w, app_h = 0.05, 1.10, 0.78
    app_y = (body_bot + body_top) / 2 - app_h / 2
    rounded_box(ax, app_x, app_y, app_w, app_h,
                "Spring\nBoot\nApp", GRAY_BOX, GRAY_BORDER, fontsize=9)

    for i, (_, ec, _, _) in enumerate(bands):
        target_y = band_ys[i] + (band_ys[i + 1] - band_ys[i]) / 2
        ax.annotate("", xy=(cl, target_y),
                    xytext=(app_x + app_w, app_y + app_h / 2),
                    arrowprops=dict(arrowstyle="-|>", color=ec, lw=1.2,
                                   mutation_scale=10), zorder=4)

    ax.text(cx_cyl, 0.40,
            "No separate vector store. No session cache. One database connection.",
            ha="center", fontsize=9, color=MID_TEXT, style="italic")

    plt.tight_layout()
    path = os.path.join(OUT_DIR, "fig4-oracle-three-kinds.png")
    plt.savefig(path, dpi=144, bbox_inches="tight", facecolor=BG)
    plt.close()
    print(f"Saved {path}")


# =============================================================================
if __name__ == "__main__":
    fig1()
    fig2()
    fig3()
    fig4()
    print("All done.")
