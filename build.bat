@echo off
setlocal
if exist "C:\Program Files\Java\jdk-17\bin\jar.exe" (
  set "PATH=C:\Program Files\Java\jdk-17\bin;%PATH%"
)
javac --release 11 -d out src\CryptogramSolver.java
if errorlevel 1 exit /b 1
copy /Y data\words.txt out\ >nul
copy /Y data\count_1w.txt out\ >nul
copy /Y data\count_2w.txt out\ >nul
copy /Y data\quotations.txt out\ >nul
jar --create --file cryptogram-solver.jar --main-class CryptogramSolver ^
  -C out CryptogramSolver.class ^
  -C out CryptogramSolver$Lexicon.class ^
  -C out CryptogramSolver$LanguageModel.class ^
  -C out CryptogramSolver$Solver.class ^
  -C out words.txt ^
  -C out count_1w.txt ^
  -C out count_2w.txt ^
  -C out quotations.txt
if errorlevel 1 exit /b 1
echo Built cryptogram-solver.jar
