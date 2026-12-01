@echo off
REM Usage : lancer-philosophes.bat [options supplémentaires]
REM   ex. : lancer-philosophes.bat --philosopher.pause-between-forks-ms=2000
set N=5
set JAR=philosopher-service\target\philosopher-service-0.0.1-SNAPSHOT.jar

for /L %%i in (0,1,4) do (
    start "Philosophe %%i" java -jar %JAR% --philosopher.id=%%i --server.port=810%%i --philosopher.count=%N% %*
)
echo %N% philosophes lances.