"""Export complete before/after PNG sheets and an offline pixel-art review page."""

import argparse
import base64
import hashlib
import html
import io
import json
import math
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
TEXTURES = ROOT / "src/main/resources/assets/hbm_ntm_rebirth/textures/block"
TOOLS = Path(__file__).parent


def png_bytes(image):
    output = io.BytesIO()
    image.save(output, format="PNG")
    return output.getvalue()


def uri(image):
    return "data:image/png;base64," + base64.b64encode(png_bytes(image)).decode("ascii")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-root", type=Path, required=True)
    parser.add_argument("--output", type=Path, default=ROOT / "build-codex-all-ore-textures/review")
    args = parser.parse_args()
    source = args.legacy_root / "src/main/resources/assets/hbm/textures/blocks"
    args.output.mkdir(parents=True, exist_ok=True)
    stone = json.loads((TOOLS / "stone-ore-texture-manifest.json").read_text(encoding="utf-8"))
    nether = json.loads((TOOLS / "nether-ore-texture-manifest.json").read_text(encoding="utf-8"))
    languages = json.loads((ROOT / "src/main/resources/assets/hbm_ntm_rebirth/lang/zh_cn.json").read_text(encoding="utf-8-sig"))
    rows = []
    for record in stone["models"]:
        original = Image.open(source / record["source"]).convert("RGBA")
        before = Image.open(ROOT / "build-codex-all-ore-textures/before" / record["texture"]).convert("RGBA")
        after = Image.open(TEXTURES / record["texture"]).convert("RGBA")
        mask = Image.open(TOOLS / record["reviewed_mask"]).convert("L")
        foreground = original.copy()
        foreground.putalpha(mask)
        group = "深板岩矿物" if record["modern_host"] == "deepslate" else "普通石头矿物"
        rows.append(dict(id=record["model"], group=group, before=before, original=original,
                         after=after, foreground=foreground, mask=mask, texture=record["texture"]))
    for record in nether["textures"]:
        original_strip = Image.open(source / record["texture"]).convert("RGBA")
        after_strip = Image.open(TEXTURES / record["texture"]).convert("RGBA")
        for frame in record["frames"]:
            index = frame["frame"]
            bounds = (0, index * 16, 16, index * 16 + 16)
            original = original_strip.crop(bounds)
            after = after_strip.crop(bounds)
            mask = Image.open(TOOLS / frame["reviewed_mask"]).convert("L")
            foreground = original.copy()
            foreground.putalpha(mask)
            if frame.get("foreground_layer"):
                foreground = Image.open(TOOLS / frame["foreground_layer"]).convert("RGBA")
            rows.append(dict(id=Path(record["texture"]).stem, group="下界矿物", before=original.copy(),
                             original=original, after=after, foreground=foreground, mask=mask,
                             texture=record["texture"], frame=index if len(record["frames"]) > 1 else None))
    rows.sort(key=lambda row: ({"普通石头矿物": 0, "深板岩矿物": 1, "下界矿物": 2}[row["group"]], row["id"], row.get("frame") or 0))
    if len(rows) != 58 or len({row["id"] for row in rows}) != 56:
        raise AssertionError("Review export must include all 56 models and all three coal frames")
    font = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 20)
    small = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 15)
    title = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 30)
    width, top, row_height = 1000, 132, 212

    def sheet(items, heading):
        canvas = Image.new("RGB", (width, top + row_height * len(items)), "#202328")
        draw = ImageDraw.Draw(canvas)
        draw.text((24, 18), heading, font=title, fill="white")
        draw.text((24, 64), "原始＝本轮修改前贴图；替换后＝本轮返工后的实际资源。像素均为最近邻放大。", font=small, fill="#d0d0d0")
        draw.text((462, 100), "原始贴图", font=font, fill="white")
        draw.text((762, 100), "替换后", font=font, fill="white")
        for position, row in enumerate(items):
            y = top + position * row_height
            draw.rectangle((0, y, width, y + row_height - 1), fill="#272b31" if position % 2 else "#202328")
            label = languages.get("block.hbm_ntm_rebirth." + row["id"], row["id"])
            draw.text((24, y + 22), f'{row["number"]:02d}  {label}', font=font, fill="white")
            draw.text((24, y + 65), row["id"], font=small, fill="#b7c0ce")
            draw.text((24, y + 96), row["group"], font=small, fill="#b7c0ce")
            if row.get("frame") is not None:
                draw.text((24, y + 128), f'动画帧 {row["frame"] + 1} / 3 · 每帧 4 tick', font=small, fill="#ffbf66")
            for x, field in ((420, "before"), (720, "after")):
                canvas.paste(row[field].resize((192, 192), Image.Resampling.NEAREST), (x, y + 8))
        return canvas

    for number, row in enumerate(rows, 1):
        row["number"] = number
    full = sheet(rows, "全部矿物：原始 — 替换后（56 种／58 帧展示）")
    full.save(args.output / "all-ores-before-after.png")
    page_links = []
    for page, start in enumerate(range(0, len(rows), 8), 1):
        name = f"page-{page:02d}.png"
        sheet(rows[start:start + 8], f"矿物前后对比 · 第 {page} / {math.ceil(len(rows) / 8)} 页").save(args.output / name)
        page_links.append(name)
    cards = []
    report = []
    for row in rows:
        label = languages.get("block.hbm_ntm_rebirth." + row["id"], row["id"])
        frame_label = f' · 帧 {row["frame"] + 1}/3' if row.get("frame") is not None else ""
        tiles = "".join(f'<figure class="{key}"><figcaption>{caption}</figcaption><img alt="{html.escape(label)} {caption}" src="{uri(row[key])}"></figure>'
                        for key, caption in (("before", "原始（任务开始时）"), ("after", "返工后"),
                                             ("original", "1.7.10 HBM 原矿"), ("foreground", "只保留的矿物层"), ("mask", "遮罩：白色保留")))
        cards.append(f'<article data-group="{row["group"]}" data-name="{html.escape(row["id"] + label)}"><h2>{row["number"]:02d} {html.escape(label)}{frame_label}</h2><p>{html.escape(row["id"])} · {row["group"]}</p><div class="tiles">{tiles}</div></article>')
        report.append({"number": row["number"], "model": row["id"], "frame": row.get("frame"), "category": row["group"],
                       "texture": row["texture"], "before_pixels_sha256": hashlib.sha256(row["before"].tobytes()).hexdigest(),
                       "after_pixels_sha256": hashlib.sha256(row["after"].tobytes()).hexdigest(),
                       "foreground_pixels": sum(bool(value) for value in row["mask"].get_flattened_data())})
    document = '''<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>全部矿物原始与替换后审核</title><style>
*{box-sizing:border-box}body{margin:0;background:#181b20;color:#eee;font:16px system-ui,"Microsoft YaHei",sans-serif}header{padding:24px;position:sticky;top:0;background:#20242cf5;z-index:2;border-bottom:1px solid #454b58}h1{font-size:24px;margin:0 0 12px}p{color:#b5bfce;line-height:1.55}input,select,button{padding:9px;margin-right:10px;background:#303744;color:#fff;border:1px solid #646b78;border-radius:5px}main{max-width:1500px;margin:auto;padding:20px}article{padding:20px;margin:0 0 20px;border:1px solid #444c59;border-radius:10px;background:#22262e}h2{margin:0;font-size:20px}.tiles{display:flex;gap:24px;flex-wrap:wrap}figure{margin:0}figcaption{padding:6px 0 12px;color:#c3ccd9}img{width:192px;height:192px;image-rendering:pixelated;cursor:zoom-in;background:repeating-conic-gradient(#414852 0 25%,#292e37 0 50%) 50%/24px 24px;border:1px solid #596170}.original,.foreground,.mask{display:none}body.details .original,body.details .foreground,body.details .mask{display:block}a{color:#8fc8ff}dialog{background:#252a32;color:#fff;max-width:96vw}dialog::backdrop{background:#000b}dialog img{width:min(70vw,640px);height:min(70vw,640px)}.links{margin-top:12px}.links a{margin-right:12px}[hidden]{display:none!important}</style>
<header><h1>全部矿物：原始 — 替换后审核</h1><p>56 个模型，煤矿三帧分别列出，共 58 行。原始列为任务开始时资源，返工后列为最终实际 PNG。独立深层岩等特殊宿主不在替换范围。点击图片可放大。</p>
<input id="search" placeholder="筛选名称或方块 ID"><select id="group"><option value="">全部分类</option><option>普通石头矿物</option><option>深板岩矿物</option><option>下界矿物</option></select><button id="details">显示原矿、透明矿物层和遮罩</button><span id="count"></span>
<div class="links"><a href="all-ores-before-after.png">下载全部原始—替换后长图</a>PAGES</div></header><main>CARDS</main><dialog id="zoom"><button id="close">关闭</button><div><img id="zoomImage" alt="放大像素预览"></div></dialog>
<script>const q=document.querySelector('#search'),g=document.querySelector('#group'),cards=[...document.querySelectorAll('article')];function filter(){let n=0;for(const c of cards){c.hidden=!(c.dataset.name.toLowerCase().includes(q.value.toLowerCase())&&(!g.value||c.dataset.group===g.value));if(!c.hidden)n++}document.querySelector('#count').textContent=n+' / 58 行'}q.oninput=filter;g.onchange=filter;filter();document.querySelector('#details').onclick=()=>document.body.classList.toggle('details');const d=document.querySelector('#zoom');for(const i of document.querySelectorAll('article img'))i.onclick=()=>{document.querySelector('#zoomImage').src=i.src;d.showModal()};document.querySelector('#close').onclick=()=>d.close();</script></html>'''
    document = document.replace("PAGES", "".join(f'<a href="{name}">分页 {i}</a>' for i, name in enumerate(page_links, 1)))
    document = document.replace("CARDS", "\n".join(cards))
    (args.output / "index.html").write_text(document, encoding="utf-8")
    (args.output / "review-manifest.json").write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    # Replace the early overview as well, so no previously linked preview shows
    # obsolete extraction masks after the rework.
    overview = Image.new("RGB", (8 * 156, 7 * 168 + 40), "#202328")
    draw = ImageDraw.Draw(overview)
    draw.text((12, 8), "最终返工版：56 种矿物（下界煤另在逐帧对照中完整展示）", font=small, fill="white")
    unique_rows = list({row["id"]: row for row in rows}.values())
    for index, row in enumerate(unique_rows):
        x, y = index % 8 * 156, index // 8 * 168 + 40
        overview.paste(row["after"].resize((128, 128), Image.Resampling.NEAREST), (x + 12, y + 4))
        label = row["id"].replace("deepslate_", "deep ").replace("ore_", "").replace("cluster_", "cluster ")
        draw.text((x + 4, y + 138), label, font=ImageFont.load_default(), fill="white")
    overview.save(args.output / "final-overview.png")
    overview.save(ROOT / "build-codex-all-ore-textures/all-ore-overview.png")
    with ZipFile(args.output.parent / "ore-texture-review.zip", "w", ZIP_DEFLATED) as archive:
        for path in sorted(args.output.glob("*")):
            if path.is_file():
                archive.write(path, path.name)
    print(json.dumps({"models": 56, "displayed_frames": len(rows), "comparison_pages": len(page_links),
                      "full_image": str(args.output / "all-ores-before-after.png"), "review_page": str(args.output / "index.html")}, indent=2))


if __name__ == "__main__":
    main()
