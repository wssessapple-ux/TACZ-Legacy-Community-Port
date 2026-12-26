#!/usr/bin/env bash
# 结构门禁（ArchUnit 替代方案）。
#
# 背景：本项目测试跑在 Java 8 toolchain，而 ArchUnit 从 1.0.x 起就编译成 Java 9+
# 字节码（0.17–0.23/1.0.1 为 major 53，1.1+ 为 major 55），没有可在 Java 8 JVM 上
# 加载的版本，类加载即 UnsupportedClassVersionError。ArchUnit 本体暂缓，待 toolchain
# 升级后再接入；这里用纯文本扫描守住两条当前零违规的规则。
#
# R1: 本模组带 @Mixin / @Accessor / @Invoker 注解的类，必须落在 com.tacz.legacy.mixin 包。
# R2: 测试源码（src/test）必须命名 *Test / *Tests。
#
# 注意：纯文本扫描只做注解文本 / 路径 / 文件名判断，不做字节码级依赖分析，
# 覆盖范围有限，不能替代未来 ArchUnit 的层间单向规则。
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

fail=0

echo "== R1: Mixin/Accessor/Invoker 注解类必须落在 com.tacz.legacy.mixin 包 =="
# 扫描 main 源集；排除内嵌第三方 dev.kosmx（playerAnim 裁剪内嵌进本 mod）。
while IFS= read -r f; do
  [ -z "$f" ] && continue
  case "$f" in
    src/main/java/dev/kosmx/*|src/main/kotlin/dev/kosmx/*) continue ;;
  esac
  if ! printf '%s' "$f" | grep -qE 'com/tacz/legacy/mixin/'; then
    echo "  ✗ 注解类未归位 mixin 包: $f"
    fail=1
  fi
# 注解必须出现在行首（允许缩进），避免命中注释正文里提到的 @Accessor 等字样。
done < <(grep -rlE '^[[:space:]]*@(Mixin|Accessor|Invoker)\b' src/main \
  --include='*.java' --include='*.kt' || true)

echo "== R2: 测试类必须命名 *Test / *Tests =="
while IFS= read -r f; do
  [ -z "$f" ] && continue
  base="$(basename "$f" | sed 's/\.[^.]*$//')"
  if ! printf '%s' "$base" | grep -qE 'Test$|Tests$'; then
    echo "  ✗ 测试命名不符合 *Test/*Tests: $f"
    fail=1
  fi
done < <(find src/test -type f \( -name '*.java' -o -name '*.kt' \) | sort)

if [ "$fail" -ne 0 ]; then
  echo "结构门禁未通过"
  exit 1
fi
echo "结构门禁通过"
