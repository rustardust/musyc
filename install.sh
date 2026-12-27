#!/usr/bin/env bash
# musyc 安装脚本：构建 release 并安装到 ~/.local/bin（可用 PREFIX 覆盖）。
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PREFIX="${PREFIX:-$HOME/.local/bin}"
BIN="$ROOT/target/release/musyc"

info() { printf '\033[1;34m==>\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m警告:\033[0m %s\n' "$*" >&2; }
die() { printf '\033[1;31m错误:\033[0m %s\n' "$*" >&2; exit 1; }

if [[ "${1:-}" == "-h" || "${1:-}" == "--help" ]]; then
    cat <<EOF
用法: ./install.sh [--uninstall]

环境变量:
  PREFIX              安装前缀目录，默认 \$HOME/.local/bin
  MUSYC_DATA_DIR      数据目录，默认 \$HOME/.local/share/musyc
  MUSYC_SOURCES_DIR   内置源安装目录，默认 \$MUSYC_DATA_DIR/sources

说明:
  - 从源码构建 release 版本并安装 musyc 可执行文件
  - 把仓库内置源（sources/*.toml）安装到 ~/.local/share/musyc/sources/（可用 MUSYC_SOURCES_DIR 覆盖），已有同名文件会被覆盖
  - 把 api-server 安装到 ~/.local/share/musyc/api-server/ 并安装 npm 依赖，运行时不依赖仓库目录
  - 不会覆盖或删除 ~/.config/musyc 与 ~/.local/share/musyc 中的数据（sources/ 与 api-server/ 除外，见上）
  - --uninstall 只删除已安装的可执行文件，配置与数据需手动清理
EOF
    exit 0
fi

if [[ "${1:-}" == "--uninstall" ]]; then
    if [[ -e "$PREFIX/musyc" ]]; then
        rm -f "$PREFIX/musyc"
        info "已删除 $PREFIX/musyc"
        info "配置与数据仍保留：~/.config/musyc、~/.local/share/musyc"
    else
        info "$PREFIX/musyc 不存在，无需卸载"
    fi
    exit 0
fi

command -v cargo >/dev/null 2>&1 || die "未找到 cargo，请先安装 Rust 1.88+（https://rustup.rs）"
command -v pkg-config >/dev/null 2>&1 || warn "未找到 pkg-config，若编译 cpal 失败请安装它"

if [[ "$(uname -s)" == "Linux" ]]; then
    if command -v pkg-config >/dev/null 2>&1 && ! pkg-config --exists alsa; then
        die "缺少 ALSA 开发库。Fedora: sudo dnf install alsa-lib-devel；Debian/Ubuntu: sudo apt install libasound2-dev"
    fi
fi

info "构建 release 版本…"
cd "$ROOT"
cargo build --release

[[ -x "$BIN" ]] || die "构建完成但未找到 $BIN"

info "安装到 $PREFIX/musyc"
mkdir -p "$PREFIX"
install -Dm755 "$BIN" "$PREFIX/musyc"

# 内置源随包分发：复制到用户数据目录，删除源码后仍可用；同名文件直接覆盖，用户改动不会保留
DATA_DIR="${MUSYC_DATA_DIR:-$HOME/.local/share/musyc}"
SOURCES_DEST="${MUSYC_SOURCES_DIR:-$DATA_DIR/sources}"
if [[ -d "$ROOT/sources" ]]; then
    if [[ "$SOURCES_DEST" -ef "$ROOT/sources" ]]; then
        info "内置源已在 $SOURCES_DEST（与仓库同一目录），跳过复制"
    else
        info "安装内置源到 $SOURCES_DEST"
        mkdir -p "$SOURCES_DEST"
        install -Dm644 "$ROOT"/sources/*.toml "$SOURCES_DEST"/
    fi
fi

API_DEST="$DATA_DIR/api-server"
info "安装 API 服务到 $API_DEST"
mkdir -p "$API_DEST"
for f in index.js indie.js streetvoice.js unblock.js package.json package-lock.json start.sh stop.sh; do
    if [[ -f "$ROOT/api-server/$f" ]]; then
        install -Dm$( [[ "$f" == *.sh ]] && echo 755 || echo 644 ) "$ROOT/api-server/$f" "$API_DEST/$f"
    fi
done

if command -v node >/dev/null 2>&1; then
    info "安装 API 依赖…"
    if command -v npm >/dev/null 2>&1; then
        (cd "$API_DEST" && npm ci --no-audit --no-fund >/dev/null)
    else
        warn "未找到 npm，无法安装 API 依赖；请在 $API_DEST 中手动执行 npm ci"
    fi
else
    warn "未找到 node，无法安装 API 依赖；请安装 Node.js 18+ 后在 $API_DEST 中执行 npm ci"
fi

info "完成。运行：musyc"
case ":$PATH:" in
    *":$PREFIX:"*) ;;
    *) warn "$PREFIX 不在 PATH 中，请把它加入 PATH 后重新打开终端" ;;
esac

if command -v node >/dev/null 2>&1; then
    info "首次使用或每次开机后请启动 API：$API_DEST/start.sh"
else
    warn "未找到 node，无法运行本机网易云 API；请安装 Node.js 18+ 后执行 $API_DEST/start.sh"
fi
