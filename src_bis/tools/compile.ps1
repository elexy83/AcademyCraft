# Compile the port and write an unwrapped log to %TEMP%\ac_compile.log (then run tools/errs.sh from bash)
param([string]$Task = "compileJava")
Set-Location "C:\Users\willi\IdeaProjects\AcademyCraft\src_bis"
$env:JAVA_HOME = "C:\Users\willi\.jdks\ms-21.0.11"
& .\gradlew.bat $Task -PacCheckOnly --console=plain 2>&1 | ForEach-Object { "$_" } | Out-File -FilePath "$env:TEMP\ac_compile.log" -Encoding utf8 -Width 4096
"EXIT=$LASTEXITCODE"
