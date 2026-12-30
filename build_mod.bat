@echo off
chcp 65001 >nul
echo ============================================
echo   Multi-Upgrader 1.21.1 - Сборка .jar
echo ============================================
echo.

where java >nul 2>nul
if errorlevel 1 (
    echo [ОШИБКА] Не найден Java ^(JDK 21^).
    echo Скачай Eclipse Temurin 21 с https://adoptium.net/
    pause
    exit /b 1
)

where gradle >nul 2>nul
if errorlevel 1 (
    echo [ОШИБКА] Не найден Gradle.
    echo Проще всего: открой эту папку в IntelliJ IDEA
    echo или загрузи содержимое на GitHub ^(Actions сам соберёт .jar^).
    pause
    exit /b 1
)

echo Запуск сборки gradle build ...
call gradle build --no-daemon
if errorlevel 1 (
    echo.
    echo [ОШИБКА] Сборка завершилась с ошибкой. Проверь интернет и JDK 21.
    pause
    exit /b 1
)

echo.
echo [ГОТОВО!] Файл лежит в build\libs\multiupgrader-1.0.0.jar
explorer build\libs
pause
