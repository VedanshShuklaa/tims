#!/usr/bin/env bash
# Reproduces every number in docs/RESULTS.md. Needs Docker, Maven and JDK 21.
#   bench/run.sh all             database, builds, seeding and every measurement (about 50 minutes)
#   bench/run.sh db|build|clean  single steps
#   bench/run.sh measure old|new|nolock
#   bench/run.sh ceiling old|new 600,700,800
# Everything runs on one machine with simulated users. Credentials below are for the throwaway bench database only.
set -euo pipefail
cd "$(dirname "$0")/.."
export BENCH_DB_PASSWORD=bench-throwaway
CONTAINER=cremas-bench-mysql
BASE_COMMIT=4e4f127
MAIN_JAR=target/cremas-1.0.0.jar
JAVA_BENCH() { java -Xmx512m -cp "$(find ~/.m2 -name 'mysql-connector-j-8.0.33.jar' | head -1)" bench/CremasBench.java "$@"; }

db() {
  docker run -d --name $CONTAINER --memory 900m -p 127.0.0.1:3307:3306 -e MYSQL_ROOT_PASSWORD=$BENCH_DB_PASSWORD \
    -v cremas-bench-data:/var/lib/mysql mysql:8.0 --innodb-buffer-pool-size=256M --max-connections=100 \
    --performance-schema=OFF --skip-log-bin --innodb-redo-log-capacity=128M
  until docker exec $CONTAINER mysql -h127.0.0.1 -uroot -p$BENCH_DB_PASSWORD -e 'select 1' >/dev/null 2>&1; do sleep 1; done
  docker exec $CONTAINER mysql -uroot -p$BENCH_DB_PASSWORD -e \
    'create database if not exists cremas_old; create database if not exists cremas_new; create database if not exists cremas_test' 2>/dev/null
}

build() {
  mvn -q -DskipTests package
  rm -rf target/baseline target/nolock
  mkdir -p target/baseline target/nolock
  git archive $BASE_COMMIT | tar x -C target/baseline
  mvn -q -DskipTests -f target/baseline/pom.xml package
  # Same new code with only the row locks removed, to show what the locks are for.
  cp -r pom.xml src target/nolock/
  sed -i '/^ *@Lock(/d' target/nolock/src/main/java/com/college/cremas/repository/*.java
  mvn -q -DskipTests -f target/nolock/pom.xml package
}

start() { # variant -> sets APP_PID
  local db=$1 port=8082 jar=$MAIN_JAR
  if [ "$1" = old ]; then port=8081; jar=target/baseline/$MAIN_JAR; fi
  if [ "$1" = nolock ]; then db=new; jar=target/nolock/$MAIN_JAR; fi
  export DB_URL="jdbc:mysql://127.0.0.1:3307/cremas_$db" DB_USERNAME=root DB_PASSWORD=$BENCH_DB_PASSWORD
  export JWT_SECRET=bench-only-secret-bench-only-secret-0000
  # The original code reads these standard Spring variables, so its committed credentials are not used.
  export SPRING_DATASOURCE_URL=$DB_URL SPRING_DATASOURCE_USERNAME=root SPRING_DATASOURCE_PASSWORD=$DB_PASSWORD
  java -Xmx512m -jar "$jar" --server.port=$port --spring.jpa.show-sql=false \
    --logging.level.org.springframework.security=INFO --logging.level.com.college.cremas=WARN > "target/app-$1.log" 2>&1 &
  APP_PID=$!
  trap 'kill $APP_PID 2>/dev/null || true' EXIT
  for _ in $(seq 60); do
    if curl -sf -o /dev/null "localhost:$port/index.html"; then return; fi
    sleep 1
  done
  echo "app did not start"; tail -20 "target/app-$1.log"; exit 1
}
stop() { kill "$APP_PID" 2>/dev/null || true; wait "$APP_PID" 2>/dev/null || true; }

measure() {
  local v=$1 bv=$1 commit=$BASE_COMMIT
  if [ "$v" = nolock ]; then bv=new; fi
  if [ "$v" != old ]; then commit="$BASE_COMMIT plus feat/scale changes"; fi
  start "$v"
  JAVA_BENCH seed --variant $bv
  local args=(--variant $bv --label "$v" --commit "$commit")
  JAVA_BENCH race "${args[@]}"
  if [ "$v" != nolock ]; then
    JAVA_BENCH queries "${args[@]}"
    JAVA_BENCH endpoints "${args[@]}"
    JAVA_BENCH mixed "${args[@]}" --mix core --users "${USERS:-50,100,200,500,1000,2000}" --out "bench/results/$v-mixed-core.json"
    JAVA_BENCH mixed "${args[@]}" --mix pages --users "${USERS:-50,100,200,500,1000,2000}" --out "bench/results/$v-mixed-pages.json"
  fi
  stop
}

ceiling() { # finer steps around the point where each version stops keeping up
  local v=$1 commit=$BASE_COMMIT
  if [ "$v" != old ]; then commit="$BASE_COMMIT plus feat/scale changes"; fi
  start "$v"
  for mix in core pages; do
    JAVA_BENCH mixed --variant "$v" --label "$v" --commit "$commit" --mix $mix --users "$2" --out "bench/results/$v-ceiling-$mix.json"
  done
  stop
}

case "${1:-all}" in
  all) db; build; measure old; measure new; measure nolock; ceiling old 600,700,800; ceiling new 3000,4000,5000 ;;
  ceiling) ceiling "$2" "$3" ;;
  measure) measure "$2" ;;
  db|build) "$1" ;;
  clean) docker rm -f $CONTAINER; docker volume rm cremas-bench-data ;;
  *) sed -n 2,7p "$0"; exit 1 ;;
esac
