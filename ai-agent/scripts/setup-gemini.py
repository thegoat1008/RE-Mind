#!/usr/bin/env python3
"""User enters their own key in a local TTY. Never echo, log, or send it here."""
import getpass
import os
from pathlib import Path
import re
import sys
import tempfile
import warnings


def normalize_terminal_input(value):
    # Some VS Code terminal tasks retain xterm bracketed-paste markers.
    # Strip one complete transport wrapper only; arbitrary escape codes stay invalid.
    value = value.strip()
    if value.startswith("\x1b[200~") and value.endswith("\x1b[201~"):
        value = value[6:-6].strip()
    return value


def validate_key(key):
    # Error messages explain the problem without printing any entered text.
    if not key:
        raise ValueError("아무 글자도 입력되지 않았어요. 터미널 안을 클릭하고 키를 다시 복사해 붙여넣어 주세요.")
    if key.lower().startswith(("http://", "https://")):
        raise ValueError("웹주소가 입력됐어요. AI Studio에서 API 키의 복사 버튼으로 키 값만 복사해 주세요.")
    if "=" in key or key.startswith("export "):
        raise ValueError("설정 문장이 입력됐어요. GEMINI_API_KEY= 같은 문장 없이 키 값만 붙여넣어 주세요.")
    if any(char.isspace() for char in key):
        raise ValueError("공백이나 줄바꿈이 들어갔어요. API 키 한 개만 다시 복사해 주세요.")
    if key[:1] in (chr(34), chr(39)) or key[-1:] in (chr(34), chr(39)):
        raise ValueError("따옴표가 포함됐어요. 따옴표 없이 키 값만 입력해 주세요.")
    if len(key) < 20:
        raise ValueError("입력 내용이 너무 짧아요. 키 이름이 아닌 전체 API 키를 복사해 주세요.")
    if not re.fullmatch(r"[A-Za-z0-9._-]{20,300}", key):
        raise ValueError("API 키 이외의 문자가 포함된 것 같아요. AI Studio의 키 복사 버튼으로 다시 복사해 주세요.")


def write_configuration(project, key):
    key = normalize_terminal_input(key)
    validate_key(key)
    path = project / ".env"
    previous = path.read_text(encoding="utf-8") if path.exists() else ""
    settings = {
        "AI_PROVIDER": "gemini",
        "AI_KNOWLEDGE_DIR": "./knowledge",
        "GEMINI_API_KEY": key,
    }
    remaining = []
    for line in previous.splitlines():
        name = line.partition("=")[0].strip()
        if name not in settings:
            remaining.append(line)
    if not any(line.partition("=")[0].strip() == "GEMINI_MODEL" for line in remaining):
        remaining.append("GEMINI_MODEL=gemini-3.5-flash-lite")
    remaining.extend(name + "=" + value for name, value in settings.items())
    temporary = None
    try:
        with tempfile.NamedTemporaryFile(mode="w", encoding="utf-8", dir=str(project),
                                         prefix=".env-setup-", delete=False) as handle:
            temporary = Path(handle.name)
            handle.write("\n".join(remaining) + "\n")
        os.chmod(str(temporary), 0o600)
        os.replace(str(temporary), str(path))
        os.chmod(str(path), 0o600)
    finally:
        if temporary is not None and temporary.exists():
            temporary.unlink()


def main():
    if not sys.stdin.isatty():
        print("VS Code의 '챗봇: API 키 설정' 작업 또는 로컬 터미널에서 실행해 주세요.", file=sys.stderr)
        return 1
    print("Gemini API 키를 이 컴퓨터의 .env에 저장합니다. 입력한 글자는 화면에 나타나지 않습니다.")
    print("키를 채팅이나 브라우저 입력창에 붙이지 마세요. 취소하려면 Control + C를 누르세요.")
    while True:
        try:
            with warnings.catch_warnings():
                warnings.simplefilter("error", getpass.GetPassWarning)
                key = getpass.getpass("Gemini API 키 입력 후 Enter: ").strip()
            write_configuration(Path(__file__).resolve().parents[1], key)
            print("키 설정을 저장했습니다. 키 값은 표시하지 않습니다.")
            print("실행 중인 서버가 있으면 중지한 뒤 '챗봇: 실행' 작업을 시작해 주세요.")
            return 0
        except (KeyboardInterrupt, EOFError):
            print("\n키 입력을 취소했습니다.")
            return 1
        except ValueError as error:
            print(str(error), file=sys.stderr)
            print("저장하지 않았어요. 같은 자리에서 다시 입력할 수 있어요. 취소는 Control + C입니다.")
        except getpass.GetPassWarning:
            print("입력을 숨길 수 없는 터미널이라 중단했습니다. VS Code의 로컬 터미널에서 실행해 주세요.", file=sys.stderr)
            return 1
        except OSError:
            print("설정 파일을 저장하지 못했습니다. 프로젝트 폴더의 쓰기 권한을 확인해 주세요.", file=sys.stderr)
            return 1


if __name__ == "__main__":
    sys.exit(main())
