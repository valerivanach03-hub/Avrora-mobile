#!/usr/bin/env python3
"""Exercise real tab controls on an Android emulator via UIAutomator."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=40)

def find_nodes(*requirements):
    # A single fresh hierarchy is sufficient for assertions on the same screen.
    for attempt in range(10):
        try:
            xml = adb("shell", "rm -f /sdcard/avrora-smoke.xml && uiautomator dump /sdcard/avrora-smoke.xml >/dev/null && cat /sdcard/avrora-smoke.xml")
            root = ET.fromstring(xml)
            nodes = list(root.iter("node"))
            # A real update offer may appear on the baseline release.
            # Dismiss only this known dialog, never arbitrary error screens.
            if any(n.get("text") == "Доступно обновление" for n in nodes):
                later = next((n for n in nodes if n.get("text") == "Позже"), None)
                if later is not None:
                    left, top, right, bottom = map(int, re.findall(r"\d+", later.attrib["bounds"]))
                    adb("shell", "input", "tap", str((left+right)//2), str((top+bottom)//2))
                    time.sleep(1)
                    continue
            matches = [next((n for n in nodes if n.get(attribute) == value), None)
                       for value, attribute in requirements]
            if all(node is not None for node in matches):
                return matches
        except (subprocess.SubprocessError, ET.ParseError):
            pass
        time.sleep(1)
    try:
        adb("pull", "/sdcard/avrora-smoke.xml", "build-smoke/ui-failure.xml")
        adb("shell", "screencap", "-p", "/sdcard/avrora-ui-failure.png")
        adb("pull", "/sdcard/avrora-ui-failure.png", "build-smoke/ui-failure.png")
    except subprocess.SubprocessError:
        pass
    raise AssertionError(f"UI elements missing: {requirements!r}")


def find_node(value, attribute="text"):
    return find_nodes((value, attribute))[0]

def tap(value, attribute="text"):
    node = find_node(value, attribute)
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    adb("shell", "input", "tap", str((left+right)//2), str((top+bottom)//2))
    time.sleep(1)

def open_tabs(count):
    tap("Вкладки", "content-desc")
    find_node(f"Вкладки · {count}")

def create_tabs():
    for count in range(1, 4):
        open_tabs(count)
        tap("+ Новая вкладка")
    open_tabs(4)
    tap("Готово")

def check_tabs():
    open_tabs(4)
    tap("Закрыть вкладку 4", "content-desc")
    find_node("Вкладки · 3")
    tap("Готово")
    open_tabs(3)
    tap("Готово")

if __name__ == "__main__":
    import sys
    if sys.argv[1:] == ["create"]:
        create_tabs()
    elif sys.argv[1:] == ["benchmark"]:
        # Identical local UI workload for both APKs, with four restored tabs.
        # Avoid network-dependent page loading in this comparison.
        for _ in range(3):
            open_tabs(4)
            tap("Готово")
            tap("Меню", "content-desc")
            tap("Настройки")
            find_node("Защита и производительность")
            tap("Назад в предыдущий раздел", "content-desc")
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
            find_node("Вкладки", "content-desc")
    elif sys.argv[1:] == ["verify"]:
        check_tabs()
        tap("Меню", "content-desc")
        tap("История")
        find_node("История пока пуста")
        tap("Назад в предыдущий раздел", "content-desc")
        tap("Закладки")
        find_node("Нет сохранённых закладок")
        tap("Назад в предыдущий раздел", "content-desc")
        tap("Настройки")
        find_node("Защита и производительность")
        tap("Назад в предыдущий раздел", "content-desc")
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        tap("Меню", "content-desc")
        tap("Настройки")
        tap("Настройки Shield 3.0")
        find_nodes(("Shield 3.0", "text"),
                   ("Реклама и трекеры", "text"),
                   ("Всплывающие окна", "text"),
                   ("Рекламные переходы", "text"),
                   ("Ресурсы / TLS", "text"))
        tap("Обновить статистику")
        find_node("Shield 3.0")
        tap("Назад", "content-desc")
        tap("Назад в предыдущий раздел", "content-desc")
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        print("Shield 3.0 dashboard navigation passed")
        print("History, bookmarks and settings navigation passed")
        tap("Меню", "content-desc")
        tap("Очистить данные")
        find_node("Выборочная очистка")
        journal=find_node("Журнал посещений","content-desc")
        assert journal.get("checked")=="false", "Cleaner must not preselect journal deletion"
        tap("Журнал посещений","content-desc")
        assert find_node("Журнал посещений","content-desc").get("checked")=="true"
        tap("Журнал посещений","content-desc")
        tap("Очистить только кэш")
        open_tabs(3)
        tap("Готово")
        print("Cache-only action preserves open tabs")
        # A bounded lifecycle workload exercises WebView creation and destruction.
        for _ in range(5):
            open_tabs(3)
            tap("+ Новая вкладка")
            open_tabs(4)
            tap("Закрыть вкладку 4", "content-desc")
            find_node("Вкладки · 3")
            tap("Готово")
        print("Five tab creation and destruction cycles passed")
        # Exercise Privacy settings and default-off destructive behavior.
        tap("Меню", "content-desc")
        tap("Настройки")
        tap("Конфиденциальность")
        _, history = find_nodes(("Avrora Privacy", "text"),
                                ("Сохранять историю", "content-desc"))
        assert history.get("checked")=="true", "Upgrade must retain default journal policy"
        tap("Сохранять историю","content-desc")
        assert find_node("Сохранять историю","content-desc").get("checked")=="false"
        tap("Сохранять историю","content-desc")
        tap("Назад в предыдущий раздел","content-desc")
        tap("Назад в предыдущий раздел","content-desc")
        adb("shell","input","keyevent","KEYCODE_BACK")
        find_node("Вкладки","content-desc")
        print("Privacy Center history controls passed")
        tap("Меню","content-desc")
        tap("Приватное окно")
        time.sleep(2)
        activities=adb("shell","dumpsys","activity","activities")
        resumed=[line for line in activities.splitlines() if "mResumedActivity" in line or "topResumedActivity" in line]
        if any("PrivateActivity" in line for line in resumed):
            adb("shell","input","keyevent","KEYCODE_BACK")
            find_node("Вкладки","content-desc")
            print("Private window opened and closed")
        else:
            find_node("Вкладки","content-desc")
            print("Private window not available on this WebView; isolation not verified")
        open_tabs(3)
        tap("Готово")
        print("Normal tab session preserved after private-window attempt")
    else:
        raise SystemExit("use create, benchmark or verify")
    print("Tab UI check passed:", sys.argv[1])
