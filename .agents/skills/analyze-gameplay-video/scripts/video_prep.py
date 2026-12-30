#!/usr/bin/env python3
"""Prepare gameplay MP4 recordings for Microbot video-analysis subagents.

Uses ffmpeg/ffprobe (with automatic Windows Registry and WinGet discovery) for
H.264/AAC review compression and audio-preserving clips, plus OpenCV/Pillow for
percentage-based HUD crops, half-tick bursts, and multi-timestamp audit sheets.
"""

import argparse
import glob
import json
import math
import os
import re
import shutil
import statistics
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path
from typing import Dict, List, Optional, Tuple

import cv2
import numpy as np


BOSS_PRESET_ROIS = {
    "hud": (0.00, 0.00, 0.35, 0.35),
    "minimap": (0.68, 0.00, 1.00, 0.38),
    "prayer": (0.68, 0.50, 1.00, 1.00),
    "chat": (0.00, 0.75, 0.45, 1.00),
}

ACTIVITY_PRESET_ROIS = {
    "hud": (0.00, 0.00, 0.35, 0.35),
    "minimap": (0.68, 0.00, 1.00, 0.38),
    "chat": (0.00, 0.76, 0.45, 1.00),
}

NAMED_ROIS = {
    "full": (0.00, 0.00, 1.00, 1.00),
    "center": (0.20, 0.15, 0.80, 0.85),
    "hud": (0.00, 0.00, 0.35, 0.35),
    "minimap": (0.68, 0.00, 1.00, 0.38),
    "prayer": (0.68, 0.50, 1.00, 1.00),
    "chat": (0.00, 0.75, 0.45, 1.00),
    "arena": (0.14, 0.10, 0.84, 0.88),
    "orbs": (0.73, 0.06, 0.84, 0.25),
    "compass": (0.73, 0.00, 1.00, 0.26),
    "buffs": (0.00, 0.08, 0.34, 0.42),
    "inventory": (0.68, 0.50, 0.99, 0.90),
}


def find_adjacent_sidecar(path: str) -> Optional[str]:
    """Return adjacent .telemetry.jsonl sidecar path if one exists beside the given MP4."""
    abs_path = os.path.abspath(path)
    if abs_path.lower().endswith(".telemetry.jsonl") and os.path.isfile(abs_path):
        return abs_path
    p = Path(abs_path)
    candidate = p.with_suffix(".telemetry.jsonl")
    if candidate.is_file():
        return str(candidate)
    return None


def apply_scale(img: np.ndarray, scale: float) -> np.ndarray:
    """Scale image crisply (INTER_NEAREST for upscaling pixel art, INTER_AREA for downscaling)."""
    if scale is None or abs(scale - 1.0) < 1e-3:
        return img
    h, w = img.shape[:2]
    nw = max(1, int(round(w * scale)))
    nh = max(1, int(round(h * scale)))
    interp = cv2.INTER_NEAREST if scale > 1.0 else cv2.INTER_AREA
    return cv2.resize(img, (nw, nh), interpolation=interp)


def resolve_binary(name: str) -> Optional[str]:
    """Locate ffmpeg/ffprobe on PATH, Windows Registry PATH, or common install paths."""
    found = shutil.which(name)
    if found:
        return found

    if os.name != "nt":
        return None

    exe_name = f"{name}.exe" if not name.lower().endswith(".exe") else name

    # Check live Windows Registry Machine + User PATH in case WinGet installed after app start.
    try:
        import winreg

        reg_paths: List[str] = []
        for root, subkey in (
            (winreg.HKEY_LOCAL_MACHINE, r"SYSTEM\CurrentControlSet\Control\Session Manager\Environment"),
            (winreg.HKEY_CURRENT_USER, r"Environment"),
        ):
            try:
                with winreg.OpenKey(root, subkey) as key:
                    val, _ = winreg.QueryValueEx(key, "Path")
                    if val:
                        reg_paths.extend(str(val).split(";"))
            except OSError:
                continue

        for raw_dir in reg_paths:
            expanded = os.path.expandvars(raw_dir.strip().strip('"'))
            if not expanded:
                continue
            candidate = os.path.join(expanded, exe_name)
            if os.path.isfile(candidate):
                return os.path.abspath(candidate)
    except Exception:
        pass

    local_app_data = os.environ.get("LOCALAPPDATA", "")
    patterns = [
        os.path.join(local_app_data, "Microsoft", "WinGet", "Packages", "Gyan.FFmpeg*", "*", "bin", exe_name),
        os.path.join(local_app_data, "Microsoft", "WinGet", "Links", exe_name),
        os.path.join(r"C:\ffmpeg\bin", exe_name),
        os.path.join(r"C:\ProgramData\chocolatey\bin", exe_name),
    ]
    for pattern in patterns:
        matches = sorted(glob.glob(pattern), reverse=True)
        for match in matches:
            if os.path.isfile(match):
                return os.path.abspath(match)
    return None


def find_drawtext_font() -> Optional[str]:
    """Return a readable monospace or sans-serif font path for ffmpeg drawtext."""
    candidates = [
        r"C:\Windows\Fonts\arial.ttf",
        r"C:\Windows\Fonts\consola.ttf",
        r"C:\Windows\Fonts\segoeui.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/System/Library/Fonts/Helvetica.ttc",
    ]
    for path in candidates:
        if os.path.isfile(path):
            return path
    return None


def escape_ffmpeg_filter_path(path: str) -> str:
    """Escape a Windows or POSIX file path for use inside single-quoted ffmpeg filter values."""
    forward = path.replace("\\", "/")
    return forward.replace(":", r"\:")


def format_mmss(seconds: float) -> str:
    total = max(0, int(seconds))
    mins, secs = divmod(total, 60)
    return f"{mins}:{secs:02d}"


def format_stamp_token(seconds: float) -> str:
    rounded = round(float(seconds), 2)
    if abs(rounded - round(rounded)) < 1e-6:
        return f"{int(round(rounded)):03d}s"
    return f"{rounded:06.2f}s".replace(".", "p")


def even_dimensions(width: int, height: int, max_width: int) -> Tuple[int, int]:
    scale = min(1.0, float(max_width) / float(width)) if max_width > 0 and width > 0 else 1.0
    ow = max(2, int(round(width * scale)))
    oh = max(2, int(round(height * scale)))
    ow -= ow % 2
    oh -= oh % 2
    return ow, oh


def parse_stamps(raw: str) -> List[float]:
    stamps: List[float] = []
    for part in raw.split(","):
        text = part.strip()
        if not text:
            continue
        val = float(text)
        if val < 0:
            raise ValueError(f"Negative timestamp not allowed: {val}")
        stamps.append(val)
    if not stamps:
        raise ValueError("No valid timestamps provided.")
    return stamps


def parse_roi(spec: str, width: int, height: int) -> Tuple[int, int, int, int]:
    key = spec.strip().lower()
    if key in NAMED_ROIS:
        x1, y1, x2, y2 = NAMED_ROIS[key]
        return norm_roi_to_pixels((x1, y1, x2, y2), width, height)

    sep = ":" if ":" in spec and "," not in spec else ","
    parts = [p.strip() for p in spec.split(sep)]
    if len(parts) != 4:
        raise ValueError(f"Invalid ROI '{spec}'. Expected preset name or x1,y1,x2,y2 (or x1:y1:x2:y2).")
    vals = [float(p) for p in parts]
    if all(0.0 <= v <= 1.0 for v in vals):
        return norm_roi_to_pixels((vals[0], vals[1], vals[2], vals[3]), width, height)
    x1, y1, x2, y2 = (int(round(v)) for v in vals)
    x1 = max(0, min(width - 2, x1))
    y1 = max(0, min(height - 2, y1))
    x2 = max(x1 + 1, min(width, x2))
    y2 = max(y1 + 1, min(height, y2))
    return x1, y1, x2, y2


def norm_roi_to_pixels(roi: Tuple[float, float, float, float], width: int, height: int) -> Tuple[int, int, int, int]:
    x1 = max(0, min(width - 2, int(round(roi[0] * width))))
    y1 = max(0, min(height - 2, int(round(roi[1] * height))))
    x2 = max(x1 + 1, min(width, int(round(roi[2] * width))))
    y2 = max(y1 + 1, min(height, int(round(roi[3] * height))))
    return x1, y1, x2, y2


def parse_fraction(raw: Optional[str]) -> float:
    if not raw:
        return 0.0
    if "/" in raw:
        num, den = raw.split("/", 1)
        den_f = float(den)
        return float(num) / den_f if den_f > 0 else 0.0
    return float(raw)


def probe_video_info(video_path: str) -> Dict:
    abs_path = os.path.abspath(video_path)
    if not os.path.isfile(abs_path):
        raise FileNotFoundError(f"Video file not found: {abs_path}")

    ffmpeg_path = resolve_binary("ffmpeg")
    ffprobe_path = resolve_binary("ffprobe")
    size_bytes = os.path.getsize(abs_path)

    info: Dict = {
        "path": abs_path,
        "size_mb": round(size_bytes / (1024.0 * 1024.0), 2),
        "width": 0,
        "height": 0,
        "fps": 0.0,
        "frame_count": 0,
        "duration_sec": 0.0,
        "duration_mmss": "0:00",
        "video_codec": None,
        "has_audio": False,
        "audio_codec": None,
        "audio_channels": 0,
        "ffmpeg_path": ffmpeg_path,
        "ffprobe_path": ffprobe_path,
        "probe_backend": "opencv",
    }

    if ffprobe_path:
        cmd = [
            ffprobe_path,
            "-v",
            "error",
            "-print_format",
            "json",
            "-show_format",
            "-show_streams",
            abs_path,
        ]
        proc = subprocess.run(cmd, capture_output=True, text=True)
        if proc.returncode == 0 and proc.stdout.strip():
            data = json.loads(proc.stdout)
            info["probe_backend"] = "ffprobe"
            fmt = data.get("format", {})
            dur = float(fmt.get("duration") or 0.0)
            for stream in data.get("streams", []):
                codec_type = stream.get("codec_type")
                if codec_type == "video" and info["width"] == 0:
                    info["width"] = int(stream.get("width") or 0)
                    info["height"] = int(stream.get("height") or 0)
                    fps = parse_fraction(stream.get("avg_frame_rate")) or parse_fraction(stream.get("r_frame_rate"))
                    info["fps"] = round(fps, 3)
                    info["video_codec"] = stream.get("codec_name")
                    nb_frames = stream.get("nb_frames")
                    if nb_frames and str(nb_frames).isdigit():
                        info["frame_count"] = int(nb_frames)
                    if dur <= 0.0 and stream.get("duration"):
                        dur = float(stream["duration"])
                elif codec_type == "audio" and not info["has_audio"]:
                    info["has_audio"] = True
                    info["audio_codec"] = stream.get("codec_name")
                    info["audio_channels"] = int(stream.get("channels") or 0)
            info["duration_sec"] = round(dur, 2)
            if info["frame_count"] == 0 and info["fps"] > 0 and dur > 0:
                info["frame_count"] = int(round(info["fps"] * dur))

    if info["width"] == 0 or info["height"] == 0 or info["duration_sec"] <= 0:
        cap = cv2.VideoCapture(abs_path)
        if cap.isOpened():
            w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
            h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
            fps = float(cap.get(cv2.CAP_PROP_FPS) or 0.0)
            frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT) or 0)
            if info["width"] == 0:
                info["width"] = w
            if info["height"] == 0:
                info["height"] = h
            if info["fps"] == 0.0:
                info["fps"] = round(fps, 3)
            if info["frame_count"] == 0:
                info["frame_count"] = frames
            if info["duration_sec"] <= 0.0 and fps > 0 and frames > 0:
                info["duration_sec"] = round(frames / fps, 2)
        cap.release()

    info["duration_mmss"] = format_mmss(info["duration_sec"])
    info["sidecar_path"] = find_adjacent_sidecar(abs_path)
    boss_fps = 2.0 if info["duration_sec"] <= 360.0 else 1.0
    info["recommended"] = {
        "boss_fps": boss_fps,
        "activity_fps": 1.0,
        "max_width": 1280,
        "read_file_direct_ok": info["size_mb"] <= 90.0,
        "strategy": "review_and_pack" if info["has_audio"] else "pack_png",
    }
    return info


def build_drawtext_filter(offset_sec: float = 0.0, show_decimal: bool = False) -> Optional[str]:
    font_path = find_drawtext_font()
    if not font_path:
        return None
    escaped_font = escape_ffmpeg_filter_path(font_path)
    if show_decimal:
        text = rf"t=%{{pts\:hms}} (+{offset_sec:.1f}s)" if offset_sec > 0 else r"t=%{pts\:hms}"
    else:
        text = rf"t=%{{eif\:t+{int(round(offset_sec))}\:d}}s" if offset_sec > 0 else r"t=%{eif\:t\:d}s"
    return (
        f"drawtext=fontfile='{escaped_font}':text='{text}':"
        "x=(w-text_w)/2:y=10:fontsize=24:fontcolor=yellow:"
        "box=1:boxcolor=black@0.65:boxborderw=6"
    )


def run_ffmpeg_encode(
    ffmpeg_path: str,
    src_path: str,
    out_path: str,
    fps: float,
    max_width: int,
    crf: int,
    include_audio: bool,
    audio_bitrate: str,
    start_sec: Optional[float] = None,
    end_sec: Optional[float] = None,
    offset_label_sec: float = 0.0,
    show_decimal: bool = False,
) -> Tuple[bool, str, bool]:
    """Encode via ffmpeg. Returns (success, stderr_tail, used_drawtext)."""
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)

    def _build_cmd(with_drawtext: bool) -> List[str]:
        cmd = [ffmpeg_path, "-y", "-hide_banner", "-loglevel", "error"]
        if start_sec is not None:
            cmd.extend(["-ss", f"{start_sec:.3f}"])
        cmd.extend(["-i", src_path])
        if end_sec is not None and start_sec is not None:
            cmd.extend(["-t", f"{max(0.1, end_sec - start_sec):.3f}"])

        filters = [f"scale='min({max_width},iw)':-2"]
        if fps > 0:
            filters.append(f"fps={fps:.4f}")
        if with_drawtext:
            dt = build_drawtext_filter(offset_sec=offset_label_sec, show_decimal=show_decimal)
            if dt:
                filters.append(dt)
        cmd.extend(["-vf", ",".join(filters)])
        cmd.extend([
            "-c:v", "libx264",
            "-preset", "veryfast",
            "-crf", str(crf),
            "-pix_fmt", "yuv420p",
            "-movflags", "+faststart",
        ])
        if include_audio:
            cmd.extend(["-c:a", "aac", "-b:a", audio_bitrate, "-ac", "1"])
        else:
            cmd.append("-an")
        cmd.append(out_path)
        return cmd

    cmd = _build_cmd(with_drawtext=True)
    proc = subprocess.run(cmd, capture_output=True, text=True)
    if proc.returncode == 0 and os.path.isfile(out_path) and os.path.getsize(out_path) > 0:
        return True, "", True

    first_err = (proc.stderr or "").strip()
    sys.stderr.write(f"[video_prep] drawtext encode failed, retrying without drawtext: {first_err}\n")
    cmd_no_dt = _build_cmd(with_drawtext=False)
    proc2 = subprocess.run(cmd_no_dt, capture_output=True, text=True)
    if proc2.returncode == 0 and os.path.isfile(out_path) and os.path.getsize(out_path) > 0:
        return True, first_err, False
    return False, (proc2.stderr or first_err).strip(), False


def encode_opencv_fallback(
    src_path: str,
    out_path: str,
    fps: float,
    max_width: int,
    start_sec: float = 0.0,
    end_sec: Optional[float] = None,
) -> Dict:
    os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
    cap = cv2.VideoCapture(src_path)
    src_fps = float(cap.get(cv2.CAP_PROP_FPS) or 30.0)
    frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT) or 0)
    w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    dur = frames / src_fps if src_fps > 0 else 0.0
    stop = min(dur, end_sec) if end_sec is not None else dur
    out_fps = fps if fps > 0 else src_fps
    ow, oh = even_dimensions(w, h, max_width)
    writer = cv2.VideoWriter(out_path, cv2.VideoWriter_fourcc(*"mp4v"), out_fps, (ow, oh))
    step = 1.0 / out_fps if out_fps > 0 else 1.0
    sec = start_sec
    written = 0
    while sec < stop:
        cap.set(cv2.CAP_PROP_POS_MSEC, sec * 1000.0)
        ok, frame = cap.read()
        if not ok:
            break
        if frame.shape[1] != ow or frame.shape[0] != oh:
            frame = cv2.resize(frame, (ow, oh), interpolation=cv2.INTER_AREA)
        draw_label(frame, f"t={sec:.1f}s ({format_mmss(sec)})", (ow // 2 - 90, 28), scale=0.7)
        writer.write(frame)
        written += 1
        sec += step
    writer.release()
    cap.release()
    return {
        "width": ow,
        "height": oh,
        "fps": round(out_fps, 3),
        "frames_written": written,
        "has_audio": False,
        "backend": "opencv-mp4v (audio stripped; ffmpeg missing)",
    }


def draw_label(img: np.ndarray, text: str, org: Tuple[int, int], scale: float = 0.6) -> None:
    cv2.putText(img, text, org, cv2.FONT_HERSHEY_SIMPLEX, scale, (0, 0, 0), 3, cv2.LINE_AA)
    cv2.putText(img, text, org, cv2.FONT_HERSHEY_SIMPLEX, scale, (0, 255, 255), 1, cv2.LINE_AA)


def pad_to_canvas(panels: List[Tuple[str, np.ndarray]], target_cols: int = 2, bg: int = 20) -> np.ndarray:
    if not panels:
        raise ValueError("No panels to compose.")
    labeled: List[np.ndarray] = []
    for title, crop in panels:
        canvas = crop.copy()
        font_scale = max(0.55, min(1.3, canvas.shape[1] / 900.0))
        y_org = max(22, int(round(28 * font_scale)))
        draw_label(canvas, title, (8, y_org), scale=font_scale)
        labeled.append(canvas)

    rows: List[np.ndarray] = []
    for i in range(0, len(labeled), target_cols):
        chunk = labeled[i : i + target_cols]
        max_h = max(c.shape[0] for c in chunk)
        padded_chunk: List[np.ndarray] = []
        for c in chunk:
            if c.shape[0] < max_h:
                c = cv2.copyMakeBorder(c, 0, max_h - c.shape[0], 0, 0, cv2.BORDER_CONSTANT, value=(bg, bg, bg))
            padded_chunk.append(c)
        rows.append(cv2.hconcat(padded_chunk))

    max_w = max(r.shape[1] for r in rows)
    final_rows: List[np.ndarray] = []
    for r in rows:
        if r.shape[1] < max_w:
            r = cv2.copyMakeBorder(r, 0, 0, 0, max_w - r.shape[1], cv2.BORDER_CONSTANT, value=(bg, bg, bg))
        final_rows.append(r)
    return cv2.vconcat(final_rows)


def extract_composite_crop(frame: np.ndarray, preset: str, stamp_sec: float, scale: float = 1.0) -> np.ndarray:
    h, w = frame.shape[:2]
    rois = BOSS_PRESET_ROIS if preset == "boss" else ACTIVITY_PRESET_ROIS
    panels: List[Tuple[str, np.ndarray]] = []
    for name, norm in rois.items():
        x1, y1, x2, y2 = norm_roi_to_pixels(norm, w, h)
        panels.append((name.upper(), apply_scale(frame[y1:y2, x1:x2], scale)))
    comp = pad_to_canvas(panels, target_cols=2)
    header = np.full((34, comp.shape[1], 3), 18, dtype=np.uint8)
    draw_label(header, f"{preset.upper()} t={stamp_sec:.2f}s ({format_mmss(stamp_sec)})  src={w}x{h}", (10, 24), scale=0.65)
    return cv2.vconcat([header, comp])


def compose_multi_roi(frame: np.ndarray, roi_specs: List[str], scale: float = 1.0) -> np.ndarray:
    """Compose one or more ROIs side-by-side at matching height with crisp scaling."""
    h, w = frame.shape[:2]
    crops: List[np.ndarray] = []
    for spec in roi_specs:
        x1, y1, x2, y2 = parse_roi(spec, w, h)
        crops.append(apply_scale(frame[y1:y2, x1:x2].copy(), scale))
    if len(crops) == 1:
        return crops[0]
    target_h = max(c.shape[0] for c in crops)
    normed: List[np.ndarray] = []
    for c in crops:
        if c.shape[0] != target_h:
            nw = max(1, int(round(c.shape[1] * target_h / c.shape[0])))
            interp = cv2.INTER_NEAREST if target_h > c.shape[0] else cv2.INTER_AREA
            c = cv2.resize(c, (nw, target_h), interpolation=interp)
        normed.append(c)
    sep = np.full((target_h, 3, 3), 60, dtype=np.uint8)
    interleaved: List[np.ndarray] = []
    for idx, c in enumerate(normed):
        if idx > 0:
            interleaved.append(sep)
        interleaved.append(c)
    return cv2.hconcat(interleaved)


def cap_width(img: np.ndarray, max_width: int) -> np.ndarray:
    if max_width > 0 and img.shape[1] > max_width:
        ratio = float(max_width) / float(img.shape[1])
        return cv2.resize(img, (max_width, max(1, int(round(img.shape[0] * ratio)))), interpolation=cv2.INTER_AREA)
    return img


def get_video_duration_and_size(video_path: str) -> Tuple[float, int, int]:
    cap = cv2.VideoCapture(os.path.abspath(video_path))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {video_path}")
    w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    fps = float(cap.get(cv2.CAP_PROP_FPS) or 0.0)
    frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT) or 0)
    cap.release()
    dur = frames / fps if fps > 0 and frames > 0 else 0.0
    return dur, w, h


def draw_calibration_grid(frame: np.ndarray) -> np.ndarray:
    img = frame.copy()
    h, w = img.shape[:2]
    for step in range(1, 10):
        frac = step / 10.0
        x = int(round(w * frac))
        y = int(round(h * frac))
        cv2.line(img, (x, 0), (x, h), (0, 255, 255), 1)
        cv2.line(img, (0, y), (w, y), (0, 255, 255), 1)
        draw_label(img, f"{frac:.1f}", (x + 3, 22), scale=0.5)
        draw_label(img, f"{frac:.1f}", (4, y - 4), scale=0.5)
    for name, norm in BOSS_PRESET_ROIS.items():
        x1, y1, x2, y2 = norm_roi_to_pixels(norm, w, h)
        cv2.rectangle(img, (x1, y1), (x2, y2), (255, 100, 255), 2)
        draw_label(img, name.upper(), (x1 + 8, y1 + 42), scale=0.6)
    return img


def read_frame_at(cap: cv2.VideoCapture, sec: float) -> Optional[np.ndarray]:
    cap.set(cv2.CAP_PROP_POS_MSEC, max(0.0, sec) * 1000.0)
    ok, frame = cap.read()
    return frame if ok else None


def cmd_probe(args: argparse.Namespace) -> int:
    info = probe_video_info(args.video)
    if args.json:
        print(json.dumps(info, indent=2))
    else:
        print(f"File: {info['path']}")
        print(f"Size: {info['size_mb']} MB (direct read_file ok: {info['recommended']['read_file_direct_ok']})")
        print(f"Video: {info['width']}x{info['height']} @ {info['fps']} FPS, {info['frame_count']} frames, {info['duration_sec']}s ({info['duration_mmss']})")
        print(f"Audio: {info['has_audio']} (codec={info['audio_codec']}, channels={info['audio_channels']})")
        print(f"Sidecar: {info['sidecar_path'] or 'NONE'}")
        print(f"ffmpeg: {info['ffmpeg_path'] or 'MISSING'}")
        print(f"ffprobe: {info['ffprobe_path'] or 'MISSING'}")
        print(f"Recommended: strategy={info['recommended']['strategy']}, boss={info['recommended']['boss_fps']} FPS, activity={info['recommended']['activity_fps']} FPS, max_width={info['recommended']['max_width']}")
    return 0


def cmd_review(args: argparse.Namespace) -> int:
    info = probe_video_info(args.video)
    fps = args.fps if args.fps > 0 else info["recommended"]["boss_fps" if args.mode == "boss" else "activity_fps"]
    include_audio = bool(info["has_audio"]) and not args.no_audio
    out_path = os.path.abspath(args.out)
    ffmpeg_path = info["ffmpeg_path"]
    max_width = args.max_width
    crf = 26

    if ffmpeg_path:
        ok, warn, used_dt = run_ffmpeg_encode(
            ffmpeg_path, info["path"], out_path, fps, max_width, crf, include_audio, "64k"
        )
        if not ok:
            raise RuntimeError(f"ffmpeg review encode failed: {warn}")
        out_info = probe_video_info(out_path)
        if out_info["size_mb"] > args.max_mb:
            fps_retry = max(0.5, fps * 0.5)
            max_width_retry = min(960, max_width)
            ok2, warn2, used_dt = run_ffmpeg_encode(
                ffmpeg_path, info["path"], out_path, fps_retry, max_width_retry, 30, include_audio, "48k"
            )
            if not ok2:
                raise RuntimeError(f"ffmpeg size-cap retry failed: {warn2}")
            out_info = probe_video_info(out_path)
            fps = fps_retry
            max_width = max_width_retry
        result = {
            "out": out_path,
            "width": out_info["width"],
            "height": out_info["height"],
            "fps": out_info["fps"],
            "duration_sec": out_info["duration_sec"],
            "size_mb": out_info["size_mb"],
            "has_audio": out_info["has_audio"],
            "used_drawtext": used_dt,
            "backend": "ffmpeg-libx264",
        }
    else:
        fb = encode_opencv_fallback(info["path"], out_path, fps, max_width)
        result = {
            "out": out_path,
            "size_mb": round(os.path.getsize(out_path) / (1024.0 * 1024.0), 2),
            **fb,
        }
    print(json.dumps(result, indent=2))
    return 0


def cmd_clip(args: argparse.Namespace) -> int:
    if args.end <= args.start:
        raise ValueError("--end must be greater than --start")
    info = probe_video_info(args.video)
    target_fps = info["fps"] if args.fps == 0 else min(args.fps, info["fps"] or args.fps)
    include_audio = bool(info["has_audio"]) and not args.no_audio
    out_path = os.path.abspath(args.out)
    ffmpeg_path = info["ffmpeg_path"]

    if ffmpeg_path:
        ok, warn, used_dt = run_ffmpeg_encode(
            ffmpeg_path,
            info["path"],
            out_path,
            target_fps,
            args.max_width,
            23,
            include_audio,
            "96k",
            start_sec=args.start,
            end_sec=args.end,
            offset_label_sec=args.start,
            show_decimal=True,
        )
        if not ok:
            raise RuntimeError(f"ffmpeg clip encode failed: {warn}")
        out_info = probe_video_info(out_path)
        result = {
            "out": out_path,
            "start_sec": args.start,
            "end_sec": args.end,
            "width": out_info["width"],
            "height": out_info["height"],
            "fps": out_info["fps"],
            "duration_sec": out_info["duration_sec"],
            "size_mb": out_info["size_mb"],
            "has_audio": out_info["has_audio"],
            "used_drawtext": used_dt,
            "backend": "ffmpeg-libx264",
        }
    else:
        fb = encode_opencv_fallback(info["path"], out_path, target_fps, args.max_width, args.start, args.end)
        result = {
            "out": out_path,
            "start_sec": args.start,
            "end_sec": args.end,
            "size_mb": round(os.path.getsize(out_path) / (1024.0 * 1024.0), 2),
            **fb,
        }
    print(json.dumps(result, indent=2))
    return 0


def cmd_crops(args: argparse.Namespace) -> int:
    if not args.out_dir and not args.out:
        raise ValueError("Provide either --out-dir or --out.")
    stamps = parse_stamps(args.stamps)
    out_file_abs = os.path.abspath(args.out) if args.out else None
    out_dir = os.path.abspath(args.out_dir) if args.out_dir else os.path.dirname(out_file_abs)
    os.makedirs(out_dir, exist_ok=True)
    cap = cv2.VideoCapture(os.path.abspath(args.video))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {args.video}")

    effective_preset = args.preset
    if effective_preset is None and not args.roi and not args.full:
        effective_preset = "boss"

    produced: List[Tuple[str, np.ndarray]] = []
    for idx, sec in enumerate(stamps):
        frame = read_frame_at(cap, sec)
        if frame is None:
            continue
        token = format_stamp_token(sec)
        h, w = frame.shape[:2]

        if idx == 0 and args.grid:
            produced.append(("calibration_grid.png", draw_calibration_grid(frame)))

        if effective_preset in ("boss", "activity"):
            produced.append((f"crop_{token}.png", extract_composite_crop(frame, effective_preset, sec, scale=args.scale)))

        if args.full or effective_preset == "full":
            produced.append((f"full_{token}.png", frame))

        if args.roi:
            x1, y1, x2, y2 = parse_roi(args.roi, w, h)
            roi_img = apply_scale(frame[y1:y2, x1:x2].copy(), args.scale)
            draw_label(roi_img, f"ROI t={sec:.2f}s ({format_mmss(sec)})", (8, 22), scale=0.55)
            produced.append((f"roi_{token}.png", roi_img))

    cap.release()
    written: List[str] = []
    if out_file_abs and len(produced) == 1:
        cv2.imwrite(out_file_abs, produced[0][1])
        written.append(out_file_abs)
    else:
        stem = Path(out_file_abs).stem if out_file_abs else ""
        for default_name, img in produced:
            fname = f"{stem}_{default_name}" if (out_file_abs and not args.out_dir) else default_name
            dest = os.path.join(out_dir, fname)
            cv2.imwrite(dest, img)
            written.append(dest)

    print(json.dumps({"out_dir": out_dir, "count": len(written), "files": written}, indent=2))
    return 0


def _is_float_token(tok: str) -> bool:
    try:
        float(tok)
        return True
    except ValueError:
        return False


def parse_roi_list(rois_arg: Optional[str], fallback_roi: str) -> List[str]:
    if not rois_arg:
        return [fallback_roi]
    raw = rois_arg.strip()
    if not raw:
        return [fallback_roi]
    if ";" in raw or "|" in raw:
        items = [part.strip() for part in re.split(r"[;|]", raw) if part.strip()]
        return items if items else [fallback_roi]
    tokens = [part.strip() for part in raw.split(",") if part.strip()]
    items: List[str] = []
    idx = 0
    while idx < len(tokens):
        if idx + 3 < len(tokens) and all(_is_float_token(t) for t in tokens[idx : idx + 4]):
            items.append(",".join(tokens[idx : idx + 4]))
            idx += 4
        else:
            items.append(tokens[idx])
            idx += 1
    return items if items else [fallback_roi]


def cmd_burst(args: argparse.Namespace) -> int:
    if args.end < args.start:
        raise ValueError("--end must be >= --start")
    if args.step <= 0:
        raise ValueError("--step must be > 0")
    if not args.out_dir and not args.out:
        raise ValueError("Provide either --out-dir or --out.")
    out_file_abs = os.path.abspath(args.out) if args.out else None
    out_dir = os.path.abspath(args.out_dir) if args.out_dir else os.path.dirname(out_file_abs)
    os.makedirs(out_dir, exist_ok=True)
    cap = cv2.VideoCapture(os.path.abspath(args.video))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {args.video}")

    roi_specs = parse_roi_list(getattr(args, "rois", None), args.roi)
    scale = getattr(args, "scale", 1.0)
    max_width = getattr(args, "max_width", 2200)

    frames: List[Tuple[str, np.ndarray]] = []
    saved_frames: List[str] = []
    sec = args.start
    while sec <= args.end + 1e-6:
        frame = read_frame_at(cap, sec)
        if frame is not None:
            crop = compose_multi_roi(frame, roi_specs, scale=scale)
            label = f"t={sec:.2f}s ({format_mmss(sec)})"
            if args.no_sheet or args.save_frames:
                f_path = os.path.join(out_dir, f"burst_{format_stamp_token(sec)}.png")
                out_single = crop.copy()
                draw_label(out_single, label, (8, 24), scale=0.6)
                cv2.imwrite(f_path, out_single)
                saved_frames.append(f_path)
            frames.append((label, crop))
        sec += args.step
    cap.release()

    sheet_path = None
    if not args.no_sheet and frames:
        sheet = pad_to_canvas(frames, target_cols=max(1, args.cols))
        sheet = cap_width(sheet, max_width)
        if out_file_abs:
            sheet_path = out_file_abs
        else:
            sheet_name = f"burst_{format_stamp_token(args.start)}_{format_stamp_token(args.end)}.png"
            sheet_path = os.path.join(out_dir, sheet_name)
        os.makedirs(os.path.dirname(sheet_path), exist_ok=True)
        cv2.imwrite(sheet_path, sheet)

    print(json.dumps({
        "out_dir": out_dir,
        "frames": len(frames),
        "rois": roi_specs,
        "sheet": sheet_path,
        "saved_frames": saved_frames,
    }, indent=2))
    return 0


def cmd_sheet(args: argparse.Namespace) -> int:
    max_tiles = max(1, getattr(args, "max_tiles", 24))
    stamps = parse_stamps(args.stamps)[:max_tiles]
    out_path = os.path.abspath(args.out)
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    cap = cv2.VideoCapture(os.path.abspath(args.video))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {args.video}")

    scale = getattr(args, "scale", 1.0)
    max_width = getattr(args, "max_width", 2200)

    tiles: List[Tuple[str, np.ndarray]] = []
    for sec in stamps:
        frame = read_frame_at(cap, sec)
        if frame is None:
            continue
        h, w = frame.shape[:2]
        hx1, hy1, hx2, hy2 = norm_roi_to_pixels((0.00, 0.00, 0.34, 0.28), w, h)
        hud = frame[hy1:hy2, hx1:hx2]
        if args.preset == "boss":
            px1, py1, px2, py2 = norm_roi_to_pixels((0.68, 0.52, 1.00, 0.94), w, h)
        else:
            px1, py1, px2, py2 = norm_roi_to_pixels((0.68, 0.08, 1.00, 0.38), w, h)
        side = frame[py1:py2, px1:px2]
        target_h = max(120, int(round(220 * max(0.5, scale))))
        hud_r = cv2.resize(hud, (max(1, int(round(hud.shape[1] * target_h / hud.shape[0]))), target_h), interpolation=cv2.INTER_AREA)
        side_r = cv2.resize(side, (max(1, int(round(side.shape[1] * target_h / side.shape[0]))), target_h), interpolation=cv2.INTER_AREA)
        strip = cv2.hconcat([hud_r, side_r])
        tiles.append((f"t={sec:.1f}s ({format_mmss(sec)})", strip))
    cap.release()

    if not tiles:
        raise RuntimeError("No frames extracted for contact sheet.")
    sheet = pad_to_canvas(tiles, target_cols=max(1, args.cols))
    sheet = cap_width(sheet, max_width)
    cv2.imwrite(out_path, sheet)
    print(json.dumps({"out": out_path, "tiles": len(tiles), "width": sheet.shape[1], "height": sheet.shape[0]}, indent=2))
    return 0


def generate_overview_pages(
    video_path: str,
    out_dir: str,
    start: float,
    end: float,
    step: float,
    roi: str,
    cols: int,
    per_page: int,
    tile_width: int,
    max_width: int,
    prefix: str = "overview",
) -> Dict:
    os.makedirs(out_dir, exist_ok=True)
    dur, _, _ = get_video_duration_and_size(video_path)
    stop = min(dur, end) if end > 0 else dur
    if stop <= start:
        stop = dur
    if step <= 0:
        raise ValueError("--step must be > 0")

    cap = cv2.VideoCapture(os.path.abspath(video_path))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {video_path}")

    tiles: List[Tuple[str, np.ndarray]] = []
    sec = start
    while sec <= stop + 1e-6:
        frame = read_frame_at(cap, sec)
        if frame is not None:
            h, w = frame.shape[:2]
            x1, y1, x2, y2 = parse_roi(roi, w, h)
            crop = frame[y1:y2, x1:x2]
            if tile_width > 0 and crop.shape[1] != tile_width:
                scale = float(tile_width) / float(crop.shape[1])
                interp = cv2.INTER_NEAREST if scale > 1.0 else cv2.INTER_AREA
                crop = cv2.resize(crop, (tile_width, max(1, int(round(crop.shape[0] * scale)))), interpolation=interp)
            tiles.append((f"t={sec:.0f}s ({format_mmss(sec)})", crop))
        sec += step
    cap.release()

    pages: List[str] = []
    page_size = max(1, per_page)
    for page_idx in range(0, len(tiles), page_size):
        chunk = tiles[page_idx : page_idx + page_size]
        sheet = cap_width(pad_to_canvas(chunk, target_cols=max(1, cols)), max_width)
        page_num = (page_idx // page_size) + 1
        out_path = os.path.join(out_dir, f"{prefix}_p{page_num:02d}.png")
        cv2.imwrite(out_path, sheet)
        pages.append(out_path)
    return {
        "out_dir": out_dir,
        "pages": pages,
        "total_frames": len(tiles),
        "step": step,
        "roi": roi,
    }


def generate_timeline_pages(
    video_path: str,
    out_path_single: Optional[str],
    out_dir: Optional[str],
    roi: str,
    start: float,
    end: float,
    step: float,
    scale: float,
    cols: int,
    per_page: int,
    max_width: int,
    prefix: str = "timeline",
) -> Dict:
    if not out_path_single and not out_dir:
        raise ValueError("Provide either --out or --out-dir.")
    dur, _, _ = get_video_duration_and_size(video_path)
    stop = min(dur, end) if end > 0 else dur
    if stop <= start:
        stop = dur
    if step <= 0:
        raise ValueError("--step must be > 0")

    target_dir = os.path.abspath(out_dir) if out_dir else os.path.dirname(os.path.abspath(out_path_single))
    os.makedirs(target_dir, exist_ok=True)
    stem = Path(out_path_single).stem if out_path_single else prefix

    cap = cv2.VideoCapture(os.path.abspath(video_path))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {video_path}")

    tiles: List[Tuple[str, np.ndarray]] = []
    sec = start
    while sec <= stop + 1e-6:
        frame = read_frame_at(cap, sec)
        if frame is not None:
            h, w = frame.shape[:2]
            x1, y1, x2, y2 = parse_roi(roi, w, h)
            crop = apply_scale(frame[y1:y2, x1:x2], scale)
            tiles.append((f"t={sec:.0f}s ({format_mmss(sec)})", crop))
        sec += step
    cap.release()

    pages: List[str] = []
    page_size = max(1, per_page)
    total_pages = max(1, math.ceil(len(tiles) / float(page_size))) if tiles else 0
    for page_idx in range(0, len(tiles), page_size):
        chunk = tiles[page_idx : page_idx + page_size]
        sheet = cap_width(pad_to_canvas(chunk, target_cols=max(1, cols)), max_width)
        page_num = (page_idx // page_size) + 1
        if out_path_single and total_pages == 1:
            out_file = os.path.abspath(out_path_single)
        else:
            out_file = os.path.join(target_dir, f"{stem}_p{page_num:02d}.png")
        cv2.imwrite(out_file, sheet)
        pages.append(out_file)

    return {
        "out_dir": target_dir,
        "pages": pages,
        "total_frames": len(tiles),
        "step": step,
        "roi": roi,
        "scale": scale,
    }


def cmd_overview(args: argparse.Namespace) -> int:
    res = generate_overview_pages(
        args.video,
        os.path.abspath(args.out_dir),
        args.start,
        args.end,
        args.step,
        args.roi,
        args.cols,
        args.per_page,
        args.tile_width,
        args.max_width,
    )
    print(json.dumps(res, indent=2))
    return 0


def cmd_timeline(args: argparse.Namespace) -> int:
    res = generate_timeline_pages(
        args.video,
        args.out,
        args.out_dir,
        args.roi,
        args.start,
        args.end,
        args.step,
        args.scale,
        args.cols,
        args.per_page,
        args.max_width,
        prefix=f"{args.roi.replace(',', '_')}_timeline",
    )
    print(json.dumps(res, indent=2))
    return 0


def poison_bucket(val: int) -> str:
    if val < -38:
        return "antivenom"
    if val < 0:
        return "antipoison"
    if val == 0:
        return "none"
    if val <= 1_000_000:
        return "poisoned"
    return "envenomed"


def _load_telemetry_events(jsonl_path: str) -> Tuple[Optional[Dict], Optional[Dict], List[Dict], int]:
    header: Optional[Dict] = None
    footer: Optional[Dict] = None
    raw_events: List[Dict] = []
    malformed_lines = 0
    with open(jsonl_path, "r", encoding="utf-8-sig", errors="replace") as fh:
        for raw_line in fh:
            line = raw_line.strip()
            if not line:
                continue
            try:
                ev = json.loads(line)
            except json.JSONDecodeError:
                malformed_lines += 1
                continue
            if not isinstance(ev, dict):
                malformed_lines += 1
                continue
            etype = ev.get("type")
            if etype == "header":
                header = {
                    "schema": ev.get("schema"),
                    "encounter": ev.get("encounter"),
                    "startedAt": ev.get("startedAt"),
                    "targetFps": ev.get("targetFps"),
                    "maxWidth": ev.get("maxWidth"),
                }
            elif etype == "footer":
                footer = {
                    "outcome": ev.get("outcome"),
                    "durationSec": ev.get("durationSec"),
                    "eventCount": ev.get("eventCount"),
                    "droppedEvents": ev.get("droppedEvents"),
                }
            else:
                raw_events.append(ev)
    return header, footer, raw_events, malformed_lines


def _short_item_label(item: Dict) -> str:
    name = item.get("name") or f"#{item.get('id')}"
    return str(name)


def _compute_inv_diff(prev_items: Dict[int, Tuple[str, int]], cur_list: List[Dict]) -> List[str]:
    cur_map: Dict[int, Tuple[str, int]] = {}
    for it in cur_list:
        iid = it.get("id")
        if isinstance(iid, int):
            cur_map[iid] = (_short_item_label(it), int(it.get("qty") or 1))
    changes: List[str] = []
    for iid in sorted(set(prev_items.keys()) | set(cur_map.keys())):
        old_name, old_q = prev_items.get(iid, ("", 0))
        new_name, new_q = cur_map.get(iid, (old_name, 0))
        delta = new_q - old_q
        if delta > 0:
            changes.append(f"+{new_name}({delta})")
        elif delta < 0:
            changes.append(f"-{old_name or new_name}({-delta})")
    return changes


def _compute_worn_diff(prev_slots: Dict[int, Tuple[int, str]], cur_list: List[Dict]) -> List[str]:
    cur_slots: Dict[int, Tuple[int, str]] = {}
    for it in cur_list:
        slot = it.get("slot")
        iid = it.get("id")
        if isinstance(slot, int) and isinstance(iid, int):
            cur_slots[slot] = (iid, _short_item_label(it))
    changes: List[str] = []
    for slot in sorted(set(prev_slots.keys()) | set(cur_slots.keys())):
        old_id, old_name = prev_slots.get(slot, (-1, "empty"))
        new_id, new_name = cur_slots.get(slot, (-1, "empty"))
        if old_id != new_id:
            changes.append(f"s{slot}:{old_name}->{new_name}")
    return changes


def _update_bounds(bounds: List[Optional[int]], val) -> None:
    if not isinstance(val, int):
        return
    if bounds[0] is None or val < bounds[0]:
        bounds[0] = val
    if bounds[1] is None or val > bounds[1]:
        bounds[1] = val


def summarize_telemetry(jsonl_path: str) -> Dict:
    header, footer, raw_events, malformed_lines = _load_telemetry_events(jsonl_path)
    tick_events: List[Dict] = []
    tick_map: Dict[int, Dict] = {}
    player_hits_taken: List[Dict] = []
    player_hits_by_splat: Dict[str, Dict[str, int]] = {}
    player_heal_total = 0
    player_heal_count = 0
    boss_dmg_total = 0
    boss_dmg_count = 0
    boss_heal_total = 0
    boss_heal_count = 0
    boss_hits_by_splat: Dict[str, Dict[str, int]] = {}

    starting_worn = None
    starting_inv = None
    prev_worn_slots: Optional[Dict[int, Tuple[int, str]]] = None
    prev_inv_map: Optional[Dict[int, Tuple[str, int]]] = None
    worn_diffs: List[Dict] = []
    inv_diffs: List[Dict] = []
    full_inv_28_ticks: List[Dict] = []
    worn_changes = 0
    inv_changes = 0

    overhead_transitions: List[Dict] = []
    rapid_overhead_flips: List[Dict] = []
    poison_transitions: List[Dict] = []
    poison_non_natural: List[Dict] = []
    near_expiry_ticks: List[Dict] = []
    poison_min = None
    poison_max = None
    last_overhead = None
    last_overhead_tick = None
    last_poison = None
    last_poison_tick = None
    last_poison_bucket = None
    prev_hp = None

    regions = set()
    player_x_bounds: List[Optional[int]] = [None, None]
    player_y_bounds: List[Optional[int]] = [None, None]
    boss_x_bounds: List[Optional[int]] = [None, None]
    boss_y_bounds: List[Optional[int]] = [None, None]
    boss_y_values = set()
    proj_profile_map: Dict[Tuple[int, bool], Dict] = {}
    boss_anim_events: Dict[str, List[Tuple[float, int]]] = defaultdict(list)

    unique_boss_npcs: Dict[str, Dict] = {}
    unique_boss_anims: Dict[str, Dict] = {}
    unique_proj_player: Dict[str, Dict] = {}
    unique_proj_other: Dict[str, Dict] = {}
    unique_gfx: Dict[str, Dict] = {}
    unique_spot_player: Dict[str, Dict] = {}
    unique_spot_boss: Dict[str, Dict] = {}
    unique_sounds: Dict[str, Dict] = {}
    unique_area_sounds: Dict[str, Dict] = {}
    unique_npcs: Dict[str, Dict] = {}
    menu_total = 0
    menu_synthetic = 0
    menu_by_action: Counter = Counter()
    prev_dest_pos = None
    player_dest_changes = 0

    def record_id(bucket: Dict[str, Dict], key_val, t_val, extra: Optional[Dict] = None) -> None:
        k = str(key_val)
        entry = bucket.get(k)
        if entry is None:
            entry = {"id": key_val, "count": 1, "first_t": t_val}
            if extra:
                entry.update(extra)
            bucket[k] = entry
        else:
            entry["count"] += 1

    for ev in raw_events:
        etype = ev.get("type")
        t_val = ev.get("t", 0.0)
        tick = ev.get("tick")

        if etype == "worn":
            items = ev.get("items", [])
            if starting_worn is None:
                starting_worn = items
                prev_worn_slots = {
                    int(it["slot"]): (int(it["id"]), _short_item_label(it))
                    for it in items
                    if isinstance(it.get("slot"), int) and isinstance(it.get("id"), int)
                }
            else:
                worn_changes += 1
                diffs = _compute_worn_diff(prev_worn_slots or {}, items)
                if diffs:
                    worn_diffs.append({"t": t_val, "tick": tick, "changes": diffs})
                prev_worn_slots = {
                    int(it["slot"]): (int(it["id"]), _short_item_label(it))
                    for it in items
                    if isinstance(it.get("slot"), int) and isinstance(it.get("id"), int)
                }
        elif etype == "inv":
            items = ev.get("items", [])
            used_slots = ev.get("usedSlots")
            if used_slots == 28:
                full_inv_28_ticks.append({"t": t_val, "tick": tick})
            if starting_inv is None:
                starting_inv = {"usedSlots": used_slots, "items": items}
                prev_inv_map = {
                    int(it["id"]): (_short_item_label(it), int(it.get("qty") or 1))
                    for it in items
                    if isinstance(it.get("id"), int)
                }
            else:
                inv_changes += 1
                diffs = _compute_inv_diff(prev_inv_map or {}, items)
                if diffs:
                    inv_diffs.append({"t": t_val, "tick": tick, "usedSlots": used_slots, "changes": diffs})
                prev_inv_map = {
                    int(it["id"]): (_short_item_label(it), int(it.get("qty") or 1))
                    for it in items
                    if isinstance(it.get("id"), int)
                }
        elif etype == "tick":
            tick_events.append(ev)
            if isinstance(tick, int):
                tick_map[tick] = ev
            hp = ev.get("hp")
            overhead = ev.get("overhead")
            poison = ev.get("poison")
            reg = ev.get("region")
            if isinstance(reg, int) and reg > 0:
                regions.add(reg)
            ppos = ev.get("pos")
            if isinstance(ppos, list) and len(ppos) >= 2:
                _update_bounds(player_x_bounds, ppos[0])
                _update_bounds(player_y_bounds, ppos[1])
            dpos = ev.get("destPos")
            if dpos is not None:
                dtuple = tuple(dpos) if isinstance(dpos, list) else dpos
                if prev_dest_pos != dtuple:
                    player_dest_changes += 1
                    prev_dest_pos = dtuple
            else:
                prev_dest_pos = None
            boss = ev.get("boss")
            if isinstance(boss, dict):
                bpos = boss.get("pos")
                if isinstance(bpos, list) and len(bpos) >= 2:
                    _update_bounds(boss_x_bounds, bpos[0])
                    _update_bounds(boss_y_bounds, bpos[1])
                    if isinstance(bpos[1], int):
                        boss_y_values.add(bpos[1])
                if boss.get("id") is not None:
                    record_id(unique_boss_npcs, boss["id"], t_val, {"name": boss.get("name")})
                if isinstance(boss.get("anim"), int) and boss["anim"] > 0:
                    record_id(unique_boss_anims, boss["anim"], t_val, {"npcId": boss.get("id")})
            if overhead is not None:
                if last_overhead is not None and overhead != last_overhead:
                    delta_ticks = (tick - last_overhead_tick) if (isinstance(tick, int) and isinstance(last_overhead_tick, int)) else None
                    tr = {"t": t_val, "tick": tick, "from": last_overhead, "to": overhead, "deltaTicks": delta_ticks}
                    overhead_transitions.append(tr)
                    if delta_ticks is not None and 0 <= delta_ticks <= 2:
                        rapid_overhead_flips.append(tr)
                last_overhead = overhead
                last_overhead_tick = tick
            if isinstance(poison, int):
                poison_min = poison if poison_min is None else min(poison_min, poison)
                poison_max = poison if poison_max is None else max(poison_max, poison)
                if -41 <= poison <= -38:
                    near_expiry_ticks.append({"t": t_val, "tick": tick, "poison": poison})
                bucket = poison_bucket(poison)
                if last_poison is None:
                    last_poison = poison
                    last_poison_tick = tick
                    last_poison_bucket = bucket
                elif poison != last_poison:
                    delta_p = poison - last_poison
                    dt = (tick - last_poison_tick) if (isinstance(tick, int) and isinstance(last_poison_tick, int)) else None
                    natural_decay = (last_poison < 0 and delta_p == 1 and dt is not None and dt >= 25)
                    if not natural_decay or bucket != last_poison_bucket:
                        poison_non_natural.append({
                            "t": t_val,
                            "tick": tick,
                            "from": last_poison,
                            "to": poison,
                            "delta": delta_p,
                            "dt": dt,
                            "fromBucket": last_poison_bucket,
                            "toBucket": bucket,
                        })
                    if bucket != last_poison_bucket:
                        poison_transitions.append({
                            "t": t_val,
                            "tick": tick,
                            "from": last_poison,
                            "to": poison,
                            "fromBucket": last_poison_bucket,
                            "toBucket": bucket,
                        })
                    last_poison = poison
                    last_poison_tick = tick
                    last_poison_bucket = bucket
            prev_hp = hp
        elif etype == "hitsplat":
            amount = ev.get("amount")
            splat_type = ev.get("splatType")
            stype_key = str(splat_type)
            if ev.get("target") == "player" and isinstance(amount, int) and amount > 0:
                entry = player_hits_by_splat.setdefault(stype_key, {"count": 0, "total": 0})
                entry["count"] += 1
                entry["total"] += amount
                if splat_type == 6:
                    player_heal_total += amount
                    player_heal_count += 1
                else:
                    tk_cur = tick_map.get(tick) if isinstance(tick, int) else None
                    tk_prev = tick_map.get(tick - 1) if isinstance(tick, int) else None
                    boss_cur = (tk_cur or {}).get("boss") if isinstance((tk_cur or {}).get("boss"), dict) else {}
                    player_hits_taken.append({
                        "t": t_val,
                        "tick": tick,
                        "amount": amount,
                        "splatType": splat_type,
                        "hp_before": (tk_prev or {}).get("hp", prev_hp),
                        "hp_after": (tk_cur or {}).get("hp"),
                        "overhead": (tk_cur or {}).get("overhead"),
                        "boss_anim": boss_cur.get("anim"),
                        "poison": (tk_cur or {}).get("poison"),
                    })
            elif ev.get("target") == "boss" and isinstance(amount, int) and amount > 0:
                entry = boss_hits_by_splat.setdefault(stype_key, {"count": 0, "total": 0})
                entry["count"] += 1
                entry["total"] += amount
                if splat_type == 6:
                    boss_heal_total += amount
                    boss_heal_count += 1
                else:
                    boss_dmg_total += amount
                    boss_dmg_count += 1
        elif etype == "proj":
            pid = ev.get("id")
            if pid is not None:
                tp = bool(ev.get("targetsPlayer"))
                target_bucket = unique_proj_player if tp else unique_proj_other
                record_id(target_bucket, pid, t_val)
                pkey = (pid, tp)
                prof = proj_profile_map.get(pkey)
                if prof is None:
                    prof = {"id": pid, "targetsPlayer": tp, "count": 0, "rc": Counter()}
                    proj_profile_map[pkey] = prof
                prof["count"] += 1
                rc_val = ev.get("remainingCycles")
                if rc_val is not None:
                    prof["rc"][str(rc_val)] += 1
        elif etype == "gfx":
            if ev.get("id") is not None:
                record_id(unique_gfx, ev["id"], t_val)
        elif etype == "spotanim":
            if ev.get("id") is not None:
                target_bucket = unique_spot_player if ev.get("target") == "player" else unique_spot_boss
                record_id(target_bucket, ev["id"], t_val)
        elif etype == "anim":
            aid = ev.get("id")
            if aid is not None:
                record_id(unique_boss_anims, aid, t_val, {"npcId": ev.get("npcId"), "name": ev.get("npcName")})
                if isinstance(tick, int):
                    boss_anim_events[str(aid)].append((t_val, tick))
        elif etype == "sound":
            if ev.get("id") is not None:
                target_bucket = unique_area_sounds if ev.get("area") else unique_sounds
                record_id(target_bucket, ev["id"], t_val)
        elif etype == "npc":
            if ev.get("id") is not None:
                record_id(unique_npcs, ev["id"], t_val, {"name": ev.get("name"), "event": ev.get("event")})
        elif etype == "menu":
            menu_total += 1
            if ev.get("synthetic"):
                menu_synthetic += 1
            menu_by_action[str(ev.get("action") or "UNKNOWN")] += 1

    # Backfill hit context if hitsplat arrived before that tick's tick event.
    for hit in player_hits_taken:
        tk = hit.get("tick")
        if isinstance(tk, int):
            tk_cur = tick_map.get(tk)
            tk_prev = tick_map.get(tk - 1)
            if hit["hp_before"] is None and tk_prev:
                hit["hp_before"] = tk_prev.get("hp")
            if hit["hp_after"] is None and tk_cur:
                hit["hp_after"] = tk_cur.get("hp")
            if hit["overhead"] is None and tk_cur:
                hit["overhead"] = tk_cur.get("overhead")
            if hit["poison"] is None and tk_cur:
                hit["poison"] = tk_cur.get("poison")
            if hit["boss_anim"] is None and tk_cur and isinstance(tk_cur.get("boss"), dict):
                hit["boss_anim"] = tk_cur["boss"].get("anim")

    boss_anim_cadence: Dict[str, Dict] = {}
    for aid_str, occs in sorted(boss_anim_events.items(), key=lambda kv: -len(kv[1])):
        occs_sorted = sorted(occs, key=lambda pair: pair[1])
        gaps = [occs_sorted[i][1] - occs_sorted[i - 1][1] for i in range(1, len(occs_sorted))]
        kept_active_prev = 0
        aid_int = int(aid_str)
        for _, tk in occs_sorted:
            prev_ev = tick_map.get(tk - 1)
            prev_boss = prev_ev.get("boss") if (prev_ev and isinstance(prev_ev.get("boss"), dict)) else {}
            if prev_boss.get("anim") == aid_int:
                kept_active_prev += 1
        boss_anim_cadence[aid_str] = {
            "count": len(occs_sorted),
            "first_t": occs_sorted[0][0],
            "last_t": occs_sorted[-1][0],
            "min_gap_ticks": min(gaps) if gaps else None,
            "median_gap_ticks": statistics.median(gaps) if gaps else None,
            "max_gap_ticks": max(gaps) if gaps else None,
            "kept_active_prev_tick": kept_active_prev,
        }

    projectile_profiles = [
        {
            "id": p["id"],
            "targetsPlayer": p["targetsPlayer"],
            "count": p["count"],
            "remainingCycles_counts": dict(sorted(p["rc"].items(), key=lambda kv: -kv[1])),
        }
        for p in sorted(proj_profile_map.values(), key=lambda x: (-x["count"], x["id"]))
    ]

    top_hits = sorted(player_hits_taken, key=lambda h: (-h["amount"], h["t"]))[:10]
    total_damage = sum(h["amount"] for h in player_hits_taken)

    last_t = max((ev.get("t", 0.0) for ev in raw_events), default=0.0)
    is_death = (footer or {}).get("outcome") == "death" or any(ev.get("hp") == 0 for ev in tick_events)
    death_window = []
    if is_death:
        cutoff = max(0.0, last_t - 10.0)
        death_window = [
            ev for ev in raw_events
            if ev.get("t", 0.0) >= cutoff and ev.get("type") in ("tick", "hitsplat", "proj", "anim", "spotanim", "sound", "menu", "npc")
        ][-60:]

    suggested: List[float] = []
    for h in top_hits:
        suggested.append(round(float(h["t"]), 1))
    for tr in rapid_overhead_flips[:10]:
        suggested.append(round(float(tr["t"]), 1))
    for pt in poison_transitions[:6]:
        suggested.append(round(float(pt["t"]), 1))
    if is_death:
        suggested.append(round(float(max(0.0, last_t - 1.5)), 1))
    suggested_stamps = sorted(set(suggested))

    def sorted_ids(bucket: Dict[str, Dict]) -> List[Dict]:
        return sorted(bucket.values(), key=lambda x: (-x["count"], x["first_t"]))

    return {
        "sidecar_path": os.path.abspath(jsonl_path),
        "malformed_lines": malformed_lines,
        "header": header,
        "footer": footer,
        "tick_count": len(tick_events),
        "starting_worn": starting_worn or [],
        "starting_inv": starting_inv or {"usedSlots": 0, "items": []},
        "worn_changes_count": worn_changes,
        "inv_changes_count": inv_changes,
        "worn_diffs": worn_diffs,
        "inv_diffs": inv_diffs,
        "full_inv_28": {
            "count": len(full_inv_28_ticks),
            "first_t": full_inv_28_ticks[0]["t"] if full_inv_28_ticks else None,
            "last_t": full_inv_28_ticks[-1]["t"] if full_inv_28_ticks else None,
            "sample_ticks": full_inv_28_ticks[:20],
        },
        "total_damage_taken": total_damage,
        "player_heal_total": player_heal_total,
        "player_heal_count": player_heal_count,
        "player_hits_taken": player_hits_taken,
        "player_hits_by_splat_type": player_hits_by_splat,
        "boss_hitsplats": {
            "total_damage": boss_dmg_total,
            "damage_count": boss_dmg_count,
            "heal_total": boss_heal_total,
            "heal_count": boss_heal_count,
            "by_splat_type": boss_hits_by_splat,
        },
        "top_hits": top_hits,
        "is_death": is_death,
        "death_window": death_window,
        "boss_anim_cadence": boss_anim_cadence,
        "spatial_bounds": {
            "regions": sorted(regions),
            "player_x": player_x_bounds,
            "player_y": player_y_bounds,
            "boss_x": boss_x_bounds,
            "boss_y": boss_y_bounds,
            "boss_unique_y": sorted(boss_y_values),
        },
        "projectile_profiles": projectile_profiles,
        "player_dest_changes_count": player_dest_changes,
        "menu_summary": {
            "total": menu_total,
            "synthetic_count": menu_synthetic,
            "by_action": dict(menu_by_action.most_common()),
        },
        "unique_ids": {
            "boss_npcs": sorted_ids(unique_boss_npcs),
            "boss_anims": sorted_ids(unique_boss_anims),
            "projectiles_player": sorted_ids(unique_proj_player),
            "projectiles_other": sorted_ids(unique_proj_other),
            "graphics_objects": sorted_ids(unique_gfx),
            "spotanims_player": sorted_ids(unique_spot_player),
            "spotanims_boss": sorted_ids(unique_spot_boss),
            "sounds": sorted_ids(unique_sounds),
            "area_sounds": sorted_ids(unique_area_sounds),
            "npcs": sorted_ids(unique_npcs),
        },
        "poison_varp": {
            "min": poison_min,
            "max": poison_max,
            "transitions": poison_transitions,
            "non_natural_deltas": poison_non_natural,
            "near_expiry_ticks": near_expiry_ticks[:30],
        },
        "overhead_transitions": {
            "count": len(overhead_transitions),
            "rapid_flips": rapid_overhead_flips,
        },
        "suggested_stamps": suggested_stamps,
    }


def _resolve_telemetry_paths(targets: List[str]) -> List[str]:
    resolved: List[str] = []
    seen = set()
    for target in targets:
        matches = glob.glob(target) if any(ch in target for ch in "*?[]") else [target]
        for m in matches:
            abs_m = os.path.abspath(m)
            if os.path.isdir(abs_m):
                for fp in sorted(glob.glob(os.path.join(abs_m, "*.telemetry.jsonl"))):
                    afp = os.path.abspath(fp)
                    if afp not in seen:
                        seen.add(afp)
                        resolved.append(afp)
            else:
                sidecar = find_adjacent_sidecar(abs_m)
                if sidecar and sidecar not in seen:
                    seen.add(sidecar)
                    resolved.append(sidecar)
    return sorted(resolved)


def _format_tick_trace_line(tk: int, tick_ev: Optional[Dict], events: List[Dict]) -> str:
    t_val = tick_ev.get("t", 0.0) if tick_ev else (events[0].get("t", 0.0) if events else 0.0)
    parts = [f"t={t_val:6.2f} tk={tk:4d}"]
    if tick_ev:
        parts.append(f"hp={tick_ev.get('hp')} pr={tick_ev.get('pray')} ovh={tick_ev.get('overhead')} poi={tick_ev.get('poison')}")
        if tick_ev.get("pos"):
            parts.append(f"p={tick_ev['pos'][:2]}")
        if tick_ev.get("destPos"):
            parts.append(f"dst={tick_ev['destPos'][:2]}")
        if tick_ev.get("interactingNpcId") is not None:
            parts.append(f"int={tick_ev['interactingNpcId']}")
        boss = tick_ev.get("boss")
        if isinstance(boss, dict):
            dead_tag = ",DEAD" if boss.get("dead") else ""
            bpos = boss.get("pos", [None, None])[:2]
            parts.append(f"b=({boss.get('id')},a={boss.get('anim')},sa={boss.get('spotanim')},{bpos}{dead_tag})")
    tags: List[str] = []
    gfx_counts: Counter = Counter()
    proj_counts: Counter = Counter()
    for ev in events:
        et = ev.get("type")
        if et == "anim":
            tags.append(f"anim:{ev.get('id')}")
        elif et == "proj":
            tp = "P" if ev.get("targetsPlayer") else "o"
            proj_counts[(ev.get("id"), ev.get("remainingCycles"), tp)] += 1
        elif et == "gfx":
            gfx_counts[ev.get("id")] += 1
        elif et == "spotanim":
            tags.append(f"sa:{ev.get('target', '?')[0]}={ev.get('id')}")
        elif et == "hitsplat":
            tags.append(f"hit:{ev.get('target', '?')[0]}={ev.get('amount')}(st{ev.get('splatType')})")
        elif et == "menu":
            syn = "SYN" if ev.get("synthetic") else "hum"
            item_s = f",it={ev.get('itemId')}" if ev.get("itemId", -1) > 0 else ""
            tags.append(f"menu:{ev.get('action')}({syn}{item_s})")
        elif et == "npc":
            tags.append(f"npc:{ev.get('event')}={ev.get('id')}")
        elif et == "sound":
            tags.append(f"snd:{ev.get('id')}{'A' if ev.get('area') else ''}")
        elif et == "_worn_diff":
            tags.append(f"worn:[{','.join(ev['changes'])}]")
        elif et == "_inv_diff":
            tags.append(f"inv({ev.get('usedSlots')}):[{','.join(ev['changes'])}]")
    for (pid, rc, tp), cnt in sorted(proj_counts.items()):
        mult = f"x{cnt}" if cnt > 1 else ""
        tags.append(f"proj:{pid}@{rc}{tp}{mult}")
    for gid, cnt in sorted(gfx_counts.items()):
        mult = f"x{cnt}" if cnt > 1 else ""
        tags.append(f"gfx:{gid}{mult}")
    if tags:
        parts.append(" ".join(tags))
    return " ".join(parts)


def _index_events_by_tick(raw_events: List[Dict], summary: Dict) -> Tuple[Dict[int, Dict], Dict[int, List[Dict]]]:
    tick_map: Dict[int, Dict] = {}
    by_tick: Dict[int, List[Dict]] = defaultdict(list)
    for ev in raw_events:
        tk = ev.get("tick")
        if not isinstance(tk, int):
            continue
        et = ev.get("type")
        if et == "tick":
            tick_map[tk] = ev
        elif et not in ("worn", "inv"):
            by_tick[tk].append(ev)
    for wd in summary.get("worn_diffs", []):
        tk = wd.get("tick")
        if isinstance(tk, int):
            by_tick[tk].append({"type": "_worn_diff", "t": wd.get("t", 0.0), "changes": wd["changes"]})
    for idf in summary.get("inv_diffs", []):
        tk = idf.get("tick")
        if isinstance(tk, int):
            by_tick[tk].append({"type": "_inv_diff", "t": idf.get("t", 0.0), "usedSlots": idf.get("usedSlots"), "changes": idf["changes"]})
    return tick_map, by_tick


def cmd_trace(args: argparse.Namespace) -> int:
    sidecars = _resolve_telemetry_paths(args.paths)
    if not sidecars:
        raise FileNotFoundError(f"No .telemetry.jsonl sidecars matched: {args.paths}")

    if args.spatial:
        combined_px: List[Optional[int]] = [None, None]
        combined_py: List[Optional[int]] = [None, None]
        combined_bx: List[Optional[int]] = [None, None]
        combined_by: List[Optional[int]] = [None, None]
        px_by_boss_y: Dict[int, List[Optional[int]]] = {}
        proj_offsets: Dict[Tuple[int, bool, Optional[int]], Dict] = {}
        per_file: List[Dict] = []
        for fp in sidecars:
            _, _, raw_events, _ = _load_telemetry_events(fp)
            tick_map: Dict[int, Dict] = {}
            fpx: List[Optional[int]] = [None, None]
            fpy: List[Optional[int]] = [None, None]
            fbx: List[Optional[int]] = [None, None]
            fby: List[Optional[int]] = [None, None]
            for ev in raw_events:
                if ev.get("type") == "tick":
                    tk = ev.get("tick")
                    if isinstance(tk, int):
                        tick_map[tk] = ev
                    pp = ev.get("pos")
                    bp = (ev.get("boss") or {}).get("pos") if isinstance(ev.get("boss"), dict) else None
                    if isinstance(pp, list) and len(pp) >= 2:
                        _update_bounds(fpx, pp[0]); _update_bounds(fpy, pp[1])
                        _update_bounds(combined_px, pp[0]); _update_bounds(combined_py, pp[1])
                        if isinstance(bp, list) and len(bp) >= 2 and isinstance(bp[1], int):
                            row_b = px_by_boss_y.setdefault(bp[1], [None, None])
                            _update_bounds(row_b, pp[0])
                    if isinstance(bp, list) and len(bp) >= 2:
                        _update_bounds(fbx, bp[0]); _update_bounds(fby, bp[1])
                        _update_bounds(combined_bx, bp[0]); _update_bounds(combined_by, bp[1])
            for ev in raw_events:
                if ev.get("type") == "proj":
                    pid = ev.get("id")
                    tp = bool(ev.get("targetsPlayer"))
                    rc = ev.get("remainingCycles")
                    key = (pid, tp, rc)
                    rec = proj_offsets.setdefault(key, {"id": pid, "targetsPlayer": tp, "rc": rc, "count": 0, "dx": [None, None], "dy": [None, None]})
                    rec["count"] += 1
                    tpos = ev.get("targetPos")
                    tk_ev = tick_map.get(ev.get("tick"))
                    bpos = (tk_ev.get("boss") or {}).get("pos") if (tk_ev and isinstance(tk_ev.get("boss"), dict)) else None
                    if isinstance(tpos, list) and len(tpos) >= 2 and isinstance(bpos, list) and len(bpos) >= 2:
                        _update_bounds(rec["dx"], tpos[0] - bpos[0])
                        _update_bounds(rec["dy"], tpos[1] - bpos[1])
            per_file.append({"file": os.path.basename(fp), "player_x": fpx, "player_y": fpy, "boss_x": fbx, "boss_y": fby})
        payload = {
            "files": len(sidecars),
            "combined": {"player_x": combined_px, "player_y": combined_py, "boss_x": combined_bx, "boss_y": combined_by},
            "player_x_by_boss_y": {str(k): v for k, v in sorted(px_by_boss_y.items())},
            "projectile_offsets": sorted(proj_offsets.values(), key=lambda x: (-x["count"], x["id"])),
            "per_file": per_file,
        }
        print(json.dumps(payload, indent=2))
        return 0

    output_lines: List[str] = []
    json_payloads: List[Dict] = []

    for fp in sidecars:
        header, footer, raw_events, _ = _load_telemetry_events(fp)
        summary = summarize_telemetry(fp)
        tick_map, by_tick = _index_events_by_tick(raw_events, summary)
        all_ticks = sorted(set(tick_map.keys()) | set(by_tick.keys()))
        fname = os.path.basename(fp)

        if args.anim is not None:
            target_anim = args.anim
            occs = [
                (ev.get("t", 0.0), ev.get("tick"))
                for ev in raw_events
                if ev.get("type") == "anim" and ev.get("id") == target_anim and isinstance(ev.get("tick"), int)
            ]
            occs.sort(key=lambda pair: pair[1])
            rows: List[Dict] = []
            prev_tk = None
            for idx, (t_val, tk) in enumerate(occs, start=1):
                gap = (tk - prev_tk) if prev_tk is not None else None
                prev_tk = tk
                prev_tick_ev = tick_map.get(tk - 1)
                prev_ba = (prev_tick_ev.get("boss") or {}).get("anim") if (prev_tick_ev and isinstance(prev_tick_ev.get("boss"), dict)) else None
                cur_tick_ev = tick_map.get(tk) or {}
                ppos = cur_tick_ev.get("pos")
                bpos = (cur_tick_ev.get("boss") or {}).get("pos") if isinstance(cur_tick_ev.get("boss"), dict) else None
                overlaps: List[str] = []
                hit_dmgs: List[int] = []
                for wtk in range(tk, tk + max(0, args.pad_after) + 1):
                    for ev in by_tick.get(wtk, []):
                        et = ev.get("type")
                        if et == "_worn_diff":
                            overlaps.append(f"t+{wtk-tk}:worn")
                        elif et == "_inv_diff":
                            overlaps.append(f"t+{wtk-tk}:inv({','.join(ev['changes'][:2])})")
                        elif et == "menu" and ev.get("synthetic"):
                            overlaps.append(f"t+{wtk-tk}:syn:{ev.get('action')}")
                        elif et == "hitsplat" and ev.get("target") == "player" and isinstance(ev.get("amount"), int) and ev["amount"] > 0:
                            hit_dmgs.append(ev["amount"])
                rows.append({
                    "idx": idx, "t": t_val, "tick": tk, "gap": gap,
                    "prev_boss_anim": prev_ba, "ppos": ppos[:2] if isinstance(ppos, list) else None,
                    "bpos": bpos[:2] if isinstance(bpos, list) else None,
                    "hit_dmgs": hit_dmgs, "overlaps": overlaps,
                })
            # Detect ticks where boss.anim stayed == target_anim without an anim event and spawned proj/gfx or hit.
            logged_ticks = {tk for _, tk in occs}
            suspected: List[Dict] = []
            for tk in all_ticks:
                if tk in logged_ticks:
                    continue
                cur = tick_map.get(tk)
                prev = tick_map.get(tk - 1)
                cur_ba = (cur.get("boss") or {}).get("anim") if (cur and isinstance(cur.get("boss"), dict)) else None
                prev_ba = (prev.get("boss") or {}).get("anim") if (prev and isinstance(prev.get("boss"), dict)) else None
                if cur_ba == target_anim and prev_ba == target_anim:
                    evs_here = by_tick.get(tk, [])
                    non_tp_projs = [e for e in evs_here if e.get("type") == "proj" and not e.get("targetsPlayer")]
                    if len(non_tp_projs) >= 2:
                        suspected.append({"tick": tk, "t": cur.get("t"), "non_tp_projs": len(non_tp_projs), "ids": sorted({e.get("id") for e in non_tp_projs})})
            if args.json:
                json_payloads.append({"file": fname, "anim": target_anim, "count": len(rows), "rows": rows, "suspected_suppressed": suspected})
            else:
                output_lines.append(f"=== {fname} anim={target_anim} count={len(rows)} ===")
                for r in rows:
                    output_lines.append(
                        f"  #{r['idx']:02d} t={r['t']:6.2f} tk={r['tick']:4d} gap={str(r['gap']):>4s} prev_ba={str(r['prev_boss_anim']):>5s} "
                        f"p={r['ppos']} b={r['bpos']} hits={r['hit_dmgs']} {','.join(r['overlaps'])}"
                    )
                if suspected:
                    output_lines.append(f"  SUSPECTED SUPPRESSED AnimationChanged (prev_ba=={target_anim}): {suspected}")
            continue

        selected_ticks: List[int] = []
        if args.around_hits:
            hit_ticks = sorted({
                h["tick"] for h in summary["player_hits_taken"]
                if isinstance(h.get("tick"), int) and h["amount"] >= args.min_dmg
            })
            windows: List[Tuple[int, int]] = []
            for htk in hit_ticks:
                lo, hi = htk - args.pad_before, htk + args.pad_after
                if windows and lo <= windows[-1][1] + 1:
                    windows[-1] = (windows[-1][0], max(windows[-1][1], hi))
                else:
                    windows.append((lo, hi))
            for lo, hi in windows:
                selected_ticks.extend([tk for tk in all_ticks if lo <= tk <= hi])
        elif args.start_tick is not None or args.end_tick is not None:
            lo = args.start_tick if args.start_tick is not None else (all_ticks[0] if all_ticks else 0)
            hi = args.end_tick if args.end_tick is not None else (all_ticks[-1] if all_ticks else 0)
            selected_ticks = [tk for tk in all_ticks if lo <= tk <= hi]
        elif args.start_t is not None or args.end_t is not None:
            lo_t = args.start_t if args.start_t is not None else 0.0
            hi_t = args.end_t if args.end_t is not None else 1e9
            for tk in all_ticks:
                tev = tick_map.get(tk)
                tval = tev.get("t") if tev else (by_tick[tk][0].get("t") if by_tick[tk] else None)
                if tval is not None and lo_t <= tval <= hi_t:
                    selected_ticks.append(tk)
        else:
            selected_ticks = all_ticks[: args.max_lines]

        if args.json:
            json_payloads.append({
                "file": fname,
                "lines": [_format_tick_trace_line(tk, tick_map.get(tk), by_tick.get(tk, [])) for tk in selected_ticks[: args.max_lines]],
                "truncated": len(selected_ticks) > args.max_lines,
            })
        else:
            output_lines.append(f"=== {fname} (schema={(header or {}).get('schema')}, outcome={(footer or {}).get('outcome')}) ===")
            prev_tk = None
            for tk in selected_ticks:
                if len(output_lines) >= args.max_lines:
                    output_lines.append(f"... truncated at --max-lines {args.max_lines}")
                    break
                if prev_tk is not None and tk > prev_tk + 1:
                    output_lines.append("  ---")
                output_lines.append(_format_tick_trace_line(tk, tick_map.get(tk), by_tick.get(tk, [])))
                prev_tk = tk

    if args.json:
        print(json.dumps(json_payloads if len(json_payloads) > 1 else json_payloads[0], indent=2))
    else:
        print("\n".join(output_lines))
    return 0


def _extract_logged_tokens(dossier_path: Optional[str]) -> Tuple[set, set]:
    if not dossier_path or not os.path.isfile(dossier_path):
        return set(), set()
    with open(dossier_path, "r", encoding="utf-8", errors="replace") as fh:
        text = fh.read()
    # Restrict deduplication to Section 1 (Video Run Log + Archived Runs).
    sec1_match = re.search(r"##\s+1\.\s+Video Run Log(.*?)(?=\n##\s+2\.|\Z)", text, re.S)
    scope = sec1_match.group(1) if sec1_match else text
    filenames = set(re.findall(r"[A-Za-z0-9._-]+\.mp4", scope))
    drive_ids = set(re.findall(r"\b[A-Za-z0-9_-]{25,45}\b", scope))
    return filenames, drive_ids


def cmd_intake(args: argparse.Namespace) -> int:
    mp4_paths: List[str] = []
    seen = set()
    for t in args.targets:
        abs_t = os.path.abspath(t)
        if os.path.isdir(abs_t):
            found = sorted(glob.glob(os.path.join(abs_t, "*.mp4")), key=lambda p: os.path.getmtime(p))
            for fp in found:
                afp = os.path.abspath(fp)
                if afp not in seen:
                    seen.add(afp)
                    mp4_paths.append(afp)
        elif os.path.isfile(abs_t) and abs_t.lower().endswith(".mp4"):
            if abs_t not in seen:
                seen.add(abs_t)
                mp4_paths.append(abs_t)

    logged_files, _ = _extract_logged_tokens(args.dossier)
    items: List[Dict] = []
    logged_count = 0
    unlogged_count = 0
    for mp4 in mp4_paths:
        fname = os.path.basename(mp4)
        is_logged = fname in logged_files
        if is_logged:
            logged_count += 1
        else:
            unlogged_count += 1
        if is_logged and not args.all:
            continue
        info = probe_video_info(mp4)
        entry: Dict = {
            "filename": fname,
            "path": mp4,
            "logged": is_logged,
            "size_mb": info["size_mb"],
            "resolution": f"{info['width']}x{info['height']}",
            "fps": info["fps"],
            "duration_sec": info["duration_sec"],
            "duration_mmss": info["duration_mmss"],
            "has_audio": info["has_audio"],
            "sidecar_path": info["sidecar_path"],
            "strategy": info["recommended"]["strategy"],
        }
        if info["sidecar_path"]:
            s = summarize_telemetry(info["sidecar_path"])
            entry["telemetry"] = {
                "schema": (s["header"] or {}).get("schema"),
                "outcome": (s["footer"] or {}).get("outcome"),
                "dropped_events": (s["footer"] or {}).get("droppedEvents"),
                "ticks": s["tick_count"],
                "player_dmg_taken": s["total_damage_taken"],
                "boss_dmg": s["boss_hitsplats"]["total_damage"],
                "boss_heal": s["boss_hitsplats"]["heal_total"],
                "rapid_prayer_flips": len(s["overhead_transitions"]["rapid_flips"]),
                "full_inv_28_count": s["full_inv_28"]["count"],
                "top_hits": [{"t": h["t"], "tk": h["tick"], "dmg": h["amount"]} for h in s["top_hits"][:5]],
            }
        items.append(entry)

    result = {
        "dossier": os.path.abspath(args.dossier) if args.dossier else None,
        "total_local": len(mp4_paths),
        "logged_count": logged_count,
        "unlogged_count": unlogged_count,
        "videos": items,
    }
    if args.json:
        print(json.dumps(result, indent=2))
    else:
        print(f"Local MP4s: {result['total_local']} (logged={logged_count}, unlogged={unlogged_count})")
        for v in items:
            tag = "LOGGED" if v["logged"] else "NEW"
            tel = v.get("telemetry")
            tel_s = f" | {tel['outcome']} dmg={tel['player_dmg_taken']} boss_dmg={tel['boss_dmg']} heal={tel['boss_heal']}" if tel else " | no sidecar"
            print(f"  [{tag}] {v['filename']} ({v['duration_mmss']}, {v['resolution']}@{v['fps']}, audio={v['has_audio']}){tel_s}")
    return 0


def cmd_telemetry(args: argparse.Namespace) -> int:
    sidecar = find_adjacent_sidecar(args.path)
    if not sidecar:
        raise FileNotFoundError(f"No .telemetry.jsonl sidecar found for: {args.path}")
    summary = summarize_telemetry(sidecar)
    if args.out:
        out_path = os.path.abspath(args.out)
        os.makedirs(os.path.dirname(out_path), exist_ok=True)
        with open(out_path, "w", encoding="utf-8") as fh:
            json.dump(summary, fh, indent=2)
    if args.json:
        print(json.dumps(summary, indent=2))
    else:
        hdr = summary["header"] or {}
        ftr = summary["footer"] or {}
        bh = summary["boss_hitsplats"]
        print(f"Sidecar: {summary['sidecar_path']} (schema={hdr.get('schema')})")
        print(f"Encounter: {hdr.get('encounter')} | Outcome: {ftr.get('outcome')} | Duration: {ftr.get('durationSec')}s | Ticks: {summary['tick_count']} | Dropped: {ftr.get('droppedEvents')}")
        print(f"Player dmg taken: {summary['total_damage_taken']} ({len(summary['player_hits_taken'])} hits) | Boss dmg: {bh['total_damage']} | Boss heal: {bh['heal_total']} ({bh['heal_count']}x)")
        print(f"Inv diffs: {len(summary['inv_diffs'])} | Worn diffs: {len(summary['worn_diffs'])} | 28/28 ticks: {summary['full_inv_28']['count']} | Rapid prayer flips: {len(summary['overhead_transitions']['rapid_flips'])}")
        print(f"Poison varp: min={summary['poison_varp']['min']}, max={summary['poison_varp']['max']}, transitions={len(summary['poison_varp']['transitions'])}, non_natural={len(summary['poison_varp']['non_natural_deltas'])}")
        print(f"Menu events: {summary['menu_summary']['total']} (synthetic={summary['menu_summary']['synthetic_count']}) | Dest changes: {summary['player_dest_changes_count']}")
        print(f"Suggested stamps: {summary['suggested_stamps']}")
    return 0


def _pick_spaced_stamps(stamps: List[float], min_gap: float = 1.5, max_count: int = 12) -> List[float]:
    picked: List[float] = []
    for s in stamps:
        if all(abs(s - existing) >= min_gap for existing in picked):
            picked.append(s)
            if len(picked) >= max_count:
                break
    return sorted(picked)


def _build_key_moments_sheet(video_path: str, stamps: List[float], out_path: str, mode: str) -> Optional[str]:
    if not stamps:
        return None
    cap = cv2.VideoCapture(os.path.abspath(video_path))
    if not cap.isOpened():
        return None
    rois = ["arena", "hud"] if mode == "boss" else ["arena", "minimap"]
    tiles: List[Tuple[str, np.ndarray]] = []
    for sec in stamps:
        frame = read_frame_at(cap, sec)
        if frame is None:
            continue
        composed = compose_multi_roi(frame, rois, scale=0.8)
        tiles.append((f"t={sec:.1f}s ({format_mmss(sec)})", composed))
    cap.release()
    if not tiles:
        return None
    sheet = cap_width(pad_to_canvas(tiles, target_cols=3), 2200)
    cv2.imwrite(out_path, sheet)
    return out_path


def cmd_pack(args: argparse.Namespace) -> int:
    info = probe_video_info(args.video)
    out_dir = os.path.abspath(args.out_dir)
    os.makedirs(out_dir, exist_ok=True)
    dur = max(0.5, info["duration_sec"])
    has_sidecar = bool(info.get("sidecar_path"))
    step = args.step if args.step > 0 else (10.0 if has_sidecar else (4.0 if dur <= 360.0 else 6.0))

    written: List[str] = []
    cap = cv2.VideoCapture(info["path"])
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {info['path']}")

    cal_sec = min(2.0, dur * 0.1)
    cal_frame = read_frame_at(cap, cal_sec)
    if cal_frame is not None:
        cal_path = os.path.join(out_dir, "calibration_grid.png")
        cv2.imwrite(cal_path, draw_calibration_grid(cal_frame))
        written.append(cal_path)

    setup_sec = min(1.5, dur * 0.05)
    setup_frame = read_frame_at(cap, setup_sec)
    if setup_frame is not None:
        h, w = setup_frame.shape[:2]
        setup_rois = [("HUD", "hud"), ("COMPASS", "compass"), ("BUFFS", "buffs"), ("INVENTORY", "inventory")]
        panels: List[Tuple[str, np.ndarray]] = []
        for title, rname in setup_rois:
            x1, y1, x2, y2 = parse_roi(rname, w, h)
            panels.append((title, apply_scale(setup_frame[y1:y2, x1:x2], 2.0)))
        setup_img = cap_width(pad_to_canvas(panels, target_cols=2), 2000)
        setup_path = os.path.join(out_dir, "opening_setup.png")
        cv2.imwrite(setup_path, setup_img)
        written.append(setup_path)
    cap.release()

    ov = generate_overview_pages(
        info["path"],
        out_dir,
        0.0,
        dur,
        step,
        "full",
        4,
        16,
        420,
        2000,
        prefix="overview",
    )
    written.extend(ov["pages"])

    orb_pages: List[str] = []
    if args.mode == "boss" and (not has_sidecar or args.with_orbs):
        tl = generate_timeline_pages(
            info["path"],
            None,
            out_dir,
            "orbs",
            0.0,
            dur,
            args.orb_step,
            2.0,
            8,
            48,
            2200,
            prefix="orbs_timeline",
        )
        orb_pages = tl["pages"]
        written.extend(orb_pages)

    telemetry_summary_path = None
    key_moments_sheet = None
    if has_sidecar:
        summary = summarize_telemetry(info["sidecar_path"])
        telemetry_summary_path = os.path.join(out_dir, "telemetry_summary.json")
        with open(telemetry_summary_path, "w", encoding="utf-8") as fh:
            json.dump(summary, fh, indent=2)
        written.append(telemetry_summary_path)
        if not args.no_key_sheet and summary["suggested_stamps"]:
            priority_stamps: List[float] = [round(float(h["t"]), 1) for h in summary["top_hits"]]
            if summary["is_death"] and summary["death_window"]:
                last_t = max((ev.get("t", 0.0) for ev in summary["death_window"]), default=0.0)
                if last_t > 0:
                    priority_stamps.append(round(float(max(0.0, last_t - 1.5)), 1))
            priority_stamps.extend(round(float(pt["t"]), 1) for pt in summary["poison_varp"]["transitions"][:4])
            priority_stamps.extend(round(float(tr["t"]), 1) for tr in summary["overhead_transitions"]["rapid_flips"][:6])
            priority_stamps.extend(summary["suggested_stamps"])
            spaced = _pick_spaced_stamps(priority_stamps, min_gap=1.5, max_count=12)
            km_path = os.path.join(out_dir, "key_moments_sheet.png")
            key_moments_sheet = _build_key_moments_sheet(info["path"], spaced, km_path, args.mode)
            if key_moments_sheet:
                written.append(key_moments_sheet)

    if info["has_audio"]:
        next_step = "inspect_pack_and_sequential_audio_review"
    elif has_sidecar:
        next_step = "inspect_telemetry_and_targeted_bursts"
    else:
        next_step = "inspect_pack_pngs"

    manifest = {
        "probe": info,
        "out_dir": out_dir,
        "files": written,
        "overview_step_sec": step,
        "overview_pages": ov["pages"],
        "orbs_timeline_pages": orb_pages,
        "key_moments_sheet": key_moments_sheet,
        "telemetry_summary_path": telemetry_summary_path,
        "recommended_next_step": next_step,
    }
    print(json.dumps(manifest, indent=2))
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Gameplay video prep tool for Microbot video analysis agents.",
        allow_abbrev=False,
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_probe = sub.add_parser("probe", help="Inspect resolution, FPS, duration, audio, and ffmpeg paths.", allow_abbrev=False)
    p_probe.add_argument("video")
    p_probe.add_argument("--json", action="store_true")
    p_probe.set_defaults(func=cmd_probe)

    p_intake = sub.add_parser("intake", help="Check local MP4s against dossier run log and summarize unlogged clips.", allow_abbrev=False)
    p_intake.add_argument("targets", nargs="+", help="Local folder(s) or MP4 file(s).")
    p_intake.add_argument("--dossier", default=None, help="Optional dossier markdown path for Run Log deduplication.")
    p_intake.add_argument("--all", action="store_true", help="Include already-logged MP4s.")
    p_intake.add_argument("--json", action="store_true")
    p_intake.set_defaults(func=cmd_intake)

    p_rev = sub.add_parser("review", help="Build a compact H.264/AAC review MP4 under 90 MB.", allow_abbrev=False)
    p_rev.add_argument("video")
    p_rev.add_argument("--out", required=True)
    p_rev.add_argument("--fps", type=float, default=0.0)
    p_rev.add_argument("--max-width", type=int, default=1280)
    p_rev.add_argument("--mode", choices=("boss", "activity"), default="boss")
    p_rev.add_argument("--no-audio", action="store_true")
    p_rev.add_argument("--max-mb", type=float, default=85.0)
    p_rev.set_defaults(func=cmd_review)

    p_clip = sub.add_parser("clip", help="Slice a short audio-preserving clip around a key moment.", allow_abbrev=False)
    p_clip.add_argument("video")
    p_clip.add_argument("--out", required=True)
    p_clip.add_argument("--start", type=float, required=True)
    p_clip.add_argument("--end", type=float, required=True)
    p_clip.add_argument("--fps", type=float, default=15.0)
    p_clip.add_argument("--max-width", type=int, default=1280)
    p_clip.add_argument("--no-audio", action="store_true")
    p_clip.set_defaults(func=cmd_clip)

    p_crops = sub.add_parser("crops", help="Extract percentage-based HUD/compass/prayer/chatbox crops.", allow_abbrev=False)
    p_crops.add_argument("video")
    p_crops.add_argument("--out-dir", default=None)
    p_crops.add_argument("--out", default=None, help="Single output PNG path (writes directly when 1 image produced).")
    p_crops.add_argument("--stamps", "--time", "--at", dest="stamps", required=True, help="Comma-separated seconds.")
    p_crops.add_argument("--preset", choices=("boss", "activity", "full"), default=None)
    p_crops.add_argument("--full", action="store_true")
    p_crops.add_argument("--roi", default=None, help="Optional ROI (preset name or x1,y1,x2,y2).")
    p_crops.add_argument("--scale", type=float, default=1.0, help="Crisp scale factor (INTER_NEAREST when >1).")
    p_crops.add_argument("--grid", action="store_true", help="Write calibration_grid.png on first timestamp.")
    p_crops.set_defaults(func=cmd_crops)

    p_burst = sub.add_parser("burst", help="Extract half-tick (0.3s) frame bursts into a contact sheet.", allow_abbrev=False)
    p_burst.add_argument("video")
    p_burst.add_argument("--out-dir", default=None)
    p_burst.add_argument("--out", default=None, help="Exact output PNG path for the contact sheet.")
    p_burst.add_argument("--start", type=float, required=True)
    p_burst.add_argument("--end", type=float, required=True)
    p_burst.add_argument("--step", type=float, default=0.3)
    p_burst.add_argument("--roi", default="full")
    p_burst.add_argument("--rois", default=None, help="ROIs separated by ';' or ',' (e.g. arena,orbs or '0.1,0,0.8,0.8;0.8,0,1,0.3').")
    p_burst.add_argument("--scale", type=float, default=1.0, help="Crisp scale factor (INTER_NEAREST when >1).")
    p_burst.add_argument("--max-width", type=int, default=2200, help="Sheet max width in pixels (0 disables downscale).")
    p_burst.add_argument("--cols", type=int, default=3)
    p_burst.add_argument("--no-sheet", action="store_true")
    p_burst.add_argument("--save-frames", action="store_true")
    p_burst.set_defaults(func=cmd_burst)

    p_sheet = sub.add_parser("sheet", help="Build a multi-timestamp audit contact sheet.", allow_abbrev=False)
    p_sheet.add_argument("video")
    p_sheet.add_argument("--out", required=True)
    p_sheet.add_argument("--stamps", "--time", "--at", dest="stamps", required=True)
    p_sheet.add_argument("--preset", choices=("boss", "activity"), default="activity")
    p_sheet.add_argument("--scale", type=float, default=1.0, help="Scale multiplier for tile height.")
    p_sheet.add_argument("--max-width", type=int, default=2200, help="Sheet max width in pixels (0 disables downscale).")
    p_sheet.add_argument("--max-tiles", type=int, default=24, help="Maximum number of timestamps included.")
    p_sheet.add_argument("--cols", type=int, default=2)
    p_sheet.set_defaults(func=cmd_sheet)

    p_ov = sub.add_parser("overview", help="Export paginated full-frame or arena overview grids across the run.", allow_abbrev=False)
    p_ov.add_argument("video")
    p_ov.add_argument("--out-dir", required=True)
    p_ov.add_argument("--start", type=float, default=0.0)
    p_ov.add_argument("--end", type=float, default=0.0)
    p_ov.add_argument("--step", type=float, default=4.0)
    p_ov.add_argument("--roi", default="full")
    p_ov.add_argument("--cols", type=int, default=4)
    p_ov.add_argument("--per-page", type=int, default=16)
    p_ov.add_argument("--tile-width", type=int, default=420)
    p_ov.add_argument("--max-width", type=int, default=2000)
    p_ov.set_defaults(func=cmd_overview)

    p_tl = sub.add_parser("timeline", help="Export periodic pixel-zoomed strips of orbs, buffs, inventory, or custom ROI.", allow_abbrev=False)
    p_tl.add_argument("video")
    p_tl.add_argument("--out", default=None)
    p_tl.add_argument("--out-dir", default=None)
    p_tl.add_argument("--roi", default="orbs")
    p_tl.add_argument("--start", type=float, default=0.0)
    p_tl.add_argument("--end", type=float, default=0.0)
    p_tl.add_argument("--step", type=float, default=3.0)
    p_tl.add_argument("--scale", type=float, default=2.0)
    p_tl.add_argument("--cols", type=int, default=8)
    p_tl.add_argument("--per-page", type=int, default=48)
    p_tl.add_argument("--max-width", type=int, default=2200)
    p_tl.set_defaults(func=cmd_timeline)

    p_tel = sub.add_parser("telemetry", help="Summarize a zero-PII .telemetry.jsonl sidecar file.", allow_abbrev=False)
    p_tel.add_argument("path", help="Path to .telemetry.jsonl or adjacent .mp4 recording.")
    p_tel.add_argument("--json", action="store_true")
    p_tel.add_argument("--out", default=None, help="Optional JSON summary output path.")
    p_tel.set_defaults(func=cmd_telemetry)

    p_tr = sub.add_parser("trace", help="Run tick-merged traces, hit windows, animation cadence tables, and spatial bounds over telemetry sidecars.", allow_abbrev=False)
    p_tr.add_argument("paths", nargs="+", help=".telemetry.jsonl, .mp4, directory, or glob pattern(s).")
    p_tr.add_argument("--start-t", type=float, default=None)
    p_tr.add_argument("--end-t", type=float, default=None)
    p_tr.add_argument("--start-tick", type=int, default=None)
    p_tr.add_argument("--end-tick", type=int, default=None)
    p_tr.add_argument("--around-hits", action="store_true")
    p_tr.add_argument("--min-dmg", type=int, default=10)
    p_tr.add_argument("--anim", type=int, default=None, help="Audit every occurrence and gap of this boss animation ID.")
    p_tr.add_argument("--spatial", action="store_true", help="Aggregate player/boss coordinate bounds and projectile offsets.")
    p_tr.add_argument("--pad-before", type=int, default=2)
    p_tr.add_argument("--pad-after", type=int, default=2)
    p_tr.add_argument("--max-lines", type=int, default=180)
    p_tr.add_argument("--json", action="store_true")
    p_tr.set_defaults(func=cmd_trace)

    p_pack = sub.add_parser("pack", help="One-command triage bundle: sidecar-aware overview, setup zoom, key moments sheet, and telemetry summary.", allow_abbrev=False)
    p_pack.add_argument("video")
    p_pack.add_argument("--out-dir", required=True)
    p_pack.add_argument("--mode", choices=("boss", "activity"), default="boss")
    p_pack.add_argument("--step", type=float, default=0.0, help="Overview step in seconds (0 = auto: 10s with sidecar, 4-6s without).")
    p_pack.add_argument("--orb-step", type=float, default=3.0)
    p_pack.add_argument("--with-orbs", action="store_true", help="Force orbs_timeline sheets even when a telemetry sidecar exists.")
    p_pack.add_argument("--no-key-sheet", action="store_true", help="Skip generating key_moments_sheet.png from telemetry suggested_stamps.")
    p_pack.set_defaults(func=cmd_pack)

    return parser


def main() -> int:
    parser = build_parser()
    args = parser.parse_args()
    try:
        return args.func(args)
    except Exception as exc:
        sys.stderr.write(f"[video_prep] ERROR: {exc}\n")
        return 1


if __name__ == "__main__":
    sys.exit(main())
