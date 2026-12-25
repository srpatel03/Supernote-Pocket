"""Python bridge for decoding Supernote .note files via supernotelib."""

from io import BytesIO
import os
import threading

import supernotelib as sn
from supernotelib.converter import ImageConverter, TextConverter

_cache_lock = threading.Lock()
_cached_key = None
_cached_notebook = None


def _load_notebook_cached(file_path: str):
    """Load a .note file with a single-entry cache keyed on path, mtime, and size."""
    global _cached_key, _cached_notebook

    if not file_path or not os.path.isfile(file_path):
        raise FileNotFoundError(f"Notebook file not found: {file_path}")

    stat = os.stat(file_path)
    key = (os.path.abspath(file_path), stat.st_mtime_ns, stat.st_size)

    with _cache_lock:
        if _cached_key != key or _cached_notebook is None:
            _cached_notebook = sn.load_notebook(file_path)
            _cached_key = key
        return _cached_notebook


def get_page_count(file_path: str) -> int:
    """Load the .note notebook and return the total page count."""
    notebook = _load_notebook_cached(file_path)
    return int(notebook.get_total_pages())


def render_page(file_path: str, page_index: int) -> dict:
    """Render a page as PNG bytes and extract any embedded recognition text.

    Returns a dictionary containing:
        - "png_bytes": bytes (PNG-encoded image of the requested page)
        - "embedded_text": str (Real-Time Recognition text, or "" if unavailable)
    """
    notebook = _load_notebook_cached(file_path)
    total_pages = int(notebook.get_total_pages())

    if page_index < 0 or page_index >= total_pages:
        raise IndexError(
            f"page_index {page_index} is out of range for notebook with {total_pages} pages."
        )

    image_converter = ImageConverter(notebook)
    pil_image = image_converter.convert(page_index)

    buffer = BytesIO()
    pil_image.save(buffer, format="PNG")
    png_bytes = buffer.getvalue()

    embedded_text = ""
    try:
        text_converter = TextConverter(notebook)
        extracted = text_converter.convert(page_index)
        if extracted is not None:
            embedded_text = str(extracted).strip()
    except Exception:
        embedded_text = ""

    return {
        "png_bytes": png_bytes,
        "embedded_text": embedded_text,
    }
