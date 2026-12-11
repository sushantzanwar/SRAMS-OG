"""
Compatibility entry point so `python backend/app.py` keeps working.
The application itself lives in the `app/` package; `run.py` is the canonical launcher.
"""

import os
import subprocess
import sys
from pathlib import Path


def _ensure_backend_venv() -> None:
    """Re-exec with `backend/.venv` when invoked using a global Python interpreter."""
    backend_dir = Path(__file__).resolve().parent
    venv_dir = backend_dir / ".venv"
    venv_python = (
        venv_dir / "Scripts" / "python.exe"
        if os.name == "nt"
        else venv_dir / "bin" / "python"
    )
    if venv_python.is_file() and Path(sys.prefix).resolve() != venv_dir.resolve():
        raise SystemExit(
            subprocess.call([str(venv_python), str(Path(__file__).resolve()), *sys.argv[1:]])
        )


if __name__ == "__main__":
    _ensure_backend_venv()

from run import main

if __name__ == "__main__":
    main()
