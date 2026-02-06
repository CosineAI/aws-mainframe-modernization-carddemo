#!/usr/bin/env sh
set -e
JOB=${JOB:-POST}
INPUT_DIR=${1:-/workspace/app/data/ASCII}
OUT_DIR=${2:-/workspace/java/out}
REF_DIR=${3:-/workspace/app/data/ASCII}
EXPORT_FILE=${4:-/workspace/java/out/export.bin}

case "" in
  REPORT)
    exec java -cp /app/app.jar com.carddemo.batch.TransactionReportJob "" "" ""
    ;;
  INTEREST)
    exec java -cp /app/app.jar com.carddemo.batch.InterestCalcJob "" "" ""
    ;;
  STATEMENTS)
    exec java -cp /app/app.jar com.carddemo.batch.StatementJob "" "" ""
    ;;
  EXPORT)
    exec java -cp /app/app.jar com.carddemo.batch.ExportJob "" "" ""
    ;;
  IMPORT)
    exec java -cp /app/app.jar com.carddemo.batch.ImportJob "" ""
    ;;
  VALIDATE_EXPORT)
    exec java -cp /app/app.jar com.carddemo.validation.ExportImportValidator "" "" ""
    ;;
  REJECTS)
    exec java -cp /app/app.jar com.carddemo.batch.DailyRejectsReportJob "" ""
    ;;
  DB_INIT)
    exec java -cp /app/app.jar com.carddemo.db.SchemaLoader
    ;;
  DB_IMPORT)
    exec java -cp /app/app.jar com.carddemo.batch.ImportToPostgresJob ""
    ;;
  DB_FAST_IMPORT)
    exec java -cp /app/app.jar com.carddemo.batch.FastImportToPostgresJob ""
    ;;
  DB_STATEMENTS)
    exec java -cp /app/app.jar com.carddemo.batch.DbStatementJob ""
    ;;
  DB_WEB)
    exec java -cp /app/app.jar com.carddemo.web.AdminUiServer
    ;;
  WEB)
    exec java -cp /app/app.jar com.carddemo.web.WebUiServer "" "${PORT:-8080}"
    ;;
  ALL)
    set +e
    echo "-- POST --"; java -jar /app/app.jar "" ""; RC1=$?
    echo "-- REPORT --"; java -cp /app/app.jar com.carddemo.batch.TransactionReportJob "" "" ""; RC2=$?
    echo "-- INTEREST --"; java -cp /app/app.jar com.carddemo.batch.InterestCalcJob "" "" ""; RC3=$?
    echo "-- STATEMENTS --"; java -cp /app/app.jar com.carddemo.batch.StatementJob "" "" ""; RC4=$?
    echo "-- EXPORT --"; java -cp /app/app.jar com.carddemo.batch.ExportJob "" "" ""; RC5=$?
    echo "-- IMPORT --"; java -cp /app/app.jar com.carddemo.batch.ImportJob "/export.bin" ""; RC6=$?
    echo "-- VALIDATE EXPORT --"; java -cp /app/app.jar com.carddemo.validation.ExportImportValidator "" "" ""; RC7=$?
    echo "-- REJECTS --"; java -cp /app/app.jar com.carddemo.batch.DailyRejectsReportJob "" ""; RC8=$?
    RC=; [  -gt  ] && RC=; [  -gt  ] && RC=; [  -gt  ] && RC=; [  -gt  ] && RC=; [  -gt  ] && RC=; [  -gt  ] && RC=; [  -gt  ] && RC=
    exit 
    ;;
  *)
    exec java -jar /app/app.jar "" ""
    ;;
esac
