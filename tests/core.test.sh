#!/usr/bin/env bash
# 测试小部件使用的纯 Java 统计逻辑（紧急数 / 未完成数 / 最优先任务）
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p tests/out
if [ ! -f tests/json.jar ]; then
  python3 - <<'PY'
import urllib.request
url = "https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar"
urllib.request.urlretrieve(url, "tests/json.jar")
print("downloaded json.jar")
PY
fi
javac -cp tests/json.jar -d tests/out src/com/dsh/todo/TodoCore.java tests/TodoCoreTest.java
java -Duser.timezone=Asia/Shanghai -cp tests/json.jar:tests/out com.dsh.todo.TodoCoreTest
