@echo off
REM Usage : lancer-philosophes.bat [options supplémentaires]
set N=5
set JAR=philosopher-service\target\philosopher-service-0.0.1-SNAPSHOT.jar
set JVM=-Xmx192m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1

for /L %%i in (0,1,4) do (
    start "Philosophe %%i" cmd /k java %JVM% -jar %JAR% --philosopher.id=%%i --server.port=810%%i --philosopher.count=%N% %*
)
echo %N% philosophes lances.