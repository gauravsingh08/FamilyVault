"""Thin AWS CLI entrypoint that avoids aws.cmd Windows .py association noise."""
from __future__ import annotations

import sys
from pathlib import Path

CLI_ROOT = Path(r"D:\ProgramsOrToolsMemory\awscli")
if str(CLI_ROOT) not in sys.path:
    sys.path.insert(0, str(CLI_ROOT))

from awscli.clidriver import main  # noqa: E402


if __name__ == "__main__":
    sys.argv[0] = "aws"
    raise SystemExit(main())
