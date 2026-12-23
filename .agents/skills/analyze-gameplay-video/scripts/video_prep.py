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
import shutil
import subprocess
import sys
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
}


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

    parts = [p.strip() for p in spec.split(",")]
    if len(parts) != 4:
        raise ValueError(f"Invalid ROI '{spec}'. Expected preset name or x1,y1,x2,y2.")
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
    boss_fps = 2.0 if info["duration_sec"] <= 360.0 else 1.0
    info["recommended"] = {
        "boss_fps": boss_fps,
        "activity_fps": 1.0,
        "max_width": 1280,
        "read_file_direct_ok": info["size_mb"] <= 90.0,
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
        draw_label(canvas, title, (8, 22), scale=0.55)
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


def extract_composite_crop(frame: np.ndarray, preset: str, stamp_sec: float) -> np.ndarray:
    h, w = frame.shape[:2]
    rois = BOSS_PRESET_ROIS if preset == "boss" else ACTIVITY_PRESET_ROIS
    panels: List[Tuple[str, np.ndarray]] = []
    for name, norm in rois.items():
        x1, y1, x2, y2 = norm_roi_to_pixels(norm, w, h)
        panels.append((name.upper(), frame[y1:y2, x1:x2]))
    comp = pad_to_canvas(panels, target_cols=2)
    header = np.full((34, comp.shape[1], 3), 18, dtype=np.uint8)
    draw_label(header, f"{preset.upper()} t={stamp_sec:.2f}s ({format_mmss(stamp_sec)})  src={w}x{h}", (10, 24), scale=0.65)
    return cv2.vconcat([header, comp])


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
        print(f"ffmpeg: {info['ffmpeg_path'] or 'MISSING'}")
        print(f"ffprobe: {info['ffprobe_path'] or 'MISSING'}")
        print(f"Recommended: boss={info['recommended']['boss_fps']} FPS, activity={info['recommended']['activity_fps']} FPS, max_width={info['recommended']['max_width']}")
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
    stamps = parse_stamps(args.stamps)
    out_dir = os.path.abspath(args.out_dir)
    os.makedirs(out_dir, exist_ok=True)
    cap = cv2.VideoCapture(os.path.abspath(args.video))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {args.video}")

    written: List[str] = []
    for idx, sec in enumerate(stamps):
        frame = read_frame_at(cap, sec)
        if frame is None:
            continue
        token = format_stamp_token(sec)
        h, w = frame.shape[:2]

        if idx == 0 and args.grid:
            grid_path = os.path.join(out_dir, "calibration_grid.png")
            cv2.imwrite(grid_path, draw_calibration_grid(frame))
            written.append(grid_path)

        if args.preset in ("boss", "activity"):
            comp_path = os.path.join(out_dir, f"crop_{token}.png")
            cv2.imwrite(comp_path, extract_composite_crop(frame, args.preset, sec))
            written.append(comp_path)

        if args.full or args.preset == "full":
            full_path = os.path.join(out_dir, f"full_{token}.png")
            cv2.imwrite(full_path, frame)
            written.append(full_path)

        if args.roi:
            x1, y1, x2, y2 = parse_roi(args.roi, w, h)
            roi_img = frame[y1:y2, x1:x2].copy()
            draw_label(roi_img, f"ROI t={sec:.2f}s ({format_mmss(sec)})", (8, 22), scale=0.55)
            roi_path = os.path.join(out_dir, f"roi_{token}.png")
            cv2.imwrite(roi_path, roi_img)
            written.append(roi_path)

    cap.release()
    print(json.dumps({"out_dir": out_dir, "count": len(written), "files": written}, indent=2))
    return 0


def cmd_burst(args: argparse.Namespace) -> int:
    if args.end < args.start:
        raise ValueError("--end must be >= --start")
    if args.step <= 0:
        raise ValueError("--step must be > 0")
    out_dir = os.path.abspath(args.out_dir)
    os.makedirs(out_dir, exist_ok=True)
    cap = cv2.VideoCapture(os.path.abspath(args.video))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {args.video}")

    frames: List[Tuple[str, np.ndarray]] = []
    saved_frames: List[str] = []
    sec = args.start
    while sec <= args.end + 1e-6:
        frame = read_frame_at(cap, sec)
        if frame is not None:
            h, w = frame.shape[:2]
            x1, y1, x2, y2 = parse_roi(args.roi, w, h)
            crop = frame[y1:y2, x1:x2].copy()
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
        max_w = 1800
        if sheet.shape[1] > max_w:
            scale = float(max_w) / float(sheet.shape[1])
            sheet = cv2.resize(sheet, (max_w, max(1, int(round(sheet.shape[0] * scale)))), interpolation=cv2.INTER_AREA)
        sheet_name = f"burst_{format_stamp_token(args.start)}_{format_stamp_token(args.end)}.png"
        sheet_path = os.path.join(out_dir, sheet_name)
        cv2.imwrite(sheet_path, sheet)

    print(json.dumps({
        "out_dir": out_dir,
        "frames": len(frames),
        "sheet": sheet_path,
        "saved_frames": saved_frames,
    }, indent=2))
    return 0


def cmd_sheet(args: argparse.Namespace) -> int:
    stamps = parse_stamps(args.stamps)[:16]
    out_path = os.path.abspath(args.out)
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    cap = cv2.VideoCapture(os.path.abspath(args.video))
    if not cap.isOpened():
        raise RuntimeError(f"Cannot open video: {args.video}")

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
        target_h = 220
        hud_r = cv2.resize(hud, (max(1, int(round(hud.shape[1] * target_h / hud.shape[0]))), target_h), interpolation=cv2.INTER_AREA)
        side_r = cv2.resize(side, (max(1, int(round(side.shape[1] * target_h / side.shape[0]))), target_h), interpolation=cv2.INTER_AREA)
        strip = cv2.hconcat([hud_r, side_r])
        tiles.append((f"t={sec:.1f}s ({format_mmss(sec)})", strip))
    cap.release()

    if not tiles:
        raise RuntimeError("No frames extracted for contact sheet.")
    sheet = pad_to_canvas(tiles, target_cols=max(1, args.cols))
    max_w = 1800
    if sheet.shape[1] > max_w:
        scale = float(max_w) / float(sheet.shape[1])
        sheet = cv2.resize(sheet, (max_w, max(1, int(round(sheet.shape[0] * scale)))), interpolation=cv2.INTER_AREA)
    cv2.imwrite(out_path, sheet)
    print(json.dumps({"out": out_path, "tiles": len(tiles), "width": sheet.shape[1], "height": sheet.shape[0]}, indent=2))
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Gameplay video prep tool for Microbot video analysis agents.")
    sub = parser.add_subparsers(dest="command", required=True)

    p_probe = sub.add_parser("probe", help="Inspect resolution, FPS, duration, audio, and ffmpeg paths.")
    p_probe.add_argument("video")
    p_probe.add_argument("--json", action="store_true")
    p_probe.set_defaults(func=cmd_probe)

    p_rev = sub.add_parser("review", help="Build a compact H.264/AAC review MP4 under 90 MB.")
    p_rev.add_argument("video")
    p_rev.add_argument("--out", required=True)
    p_rev.add_argument("--fps", type=float, default=0.0)
    p_rev.add_argument("--max-width", type=int, default=1280)
    p_rev.add_argument("--mode", choices=("boss", "activity"), default="boss")
    p_rev.add_argument("--no-audio", action="store_true")
    p_rev.add_argument("--max-mb", type=float, default=85.0)
    p_rev.set_defaults(func=cmd_review)

    p_clip = sub.add_parser("clip", help="Slice a short audio-preserving clip around a key moment.")
    p_clip.add_argument("video")
    p_clip.add_argument("--out", required=True)
    p_clip.add_argument("--start", type=float, required=True)
    p_clip.add_argument("--end", type=float, required=True)
    p_clip.add_argument("--fps", type=float, default=15.0)
    p_clip.add_argument("--max-width", type=int, default=1280)
    p_clip.add_argument("--no-audio", action="store_true")
    p_clip.set_defaults(func=cmd_clip)

    p_crops = sub.add_parser("crops", help="Extract percentage-based HUD/compass/prayer/chatbox crops.")
    p_crops.add_argument("video")
    p_crops.add_argument("--out-dir", required=True)
    p_crops.add_argument("--stamps", required=True, help="Comma-separated seconds.")
    p_crops.add_argument("--preset", choices=("boss", "activity", "full"), default="boss")
    p_crops.add_argument("--full", action="store_true")
    p_crops.add_argument("--roi", default=None, help="Optional extra ROI (preset name or x1,y1,x2,y2).")
    p_crops.add_argument("--grid", action="store_true", help="Write calibration_grid.png on first timestamp.")
    p_crops.set_defaults(func=cmd_crops)

    p_burst = sub.add_parser("burst", help="Extract half-tick (0.3s) frame bursts into a contact sheet.")
    p_burst.add_argument("video")
    p_burst.add_argument("--out-dir", required=True)
    p_burst.add_argument("--start", type=float, required=True)
    p_burst.add_argument("--end", type=float, required=True)
    p_burst.add_argument("--step", type=float, default=0.3)
    p_burst.add_argument("--roi", default="full")
    p_burst.add_argument("--cols", type=int, default=3)
    p_burst.add_argument("--no-sheet", action="store_true")
    p_burst.add_argument("--save-frames", action="store_true")
    p_burst.set_defaults(func=cmd_burst)

    p_sheet = sub.add_parser("sheet", help="Build a multi-timestamp audit contact sheet (up to 16 stamps).")
    p_sheet.add_argument("video")
    p_sheet.add_argument("--out", required=True)
    p_sheet.add_argument("--stamps", required=True)
    p_sheet.add_argument("--preset", choices=("boss", "activity"), default="activity")
    p_sheet.add_argument("--cols", type=int, default=2)
    p_sheet.set_defaults(func=cmd_sheet)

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
