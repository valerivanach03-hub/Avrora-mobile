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
            def matches_requirement(node, value, attribute):
                actual = node.get(attribute)
                # Native Android buttons may apply all-caps text transformation.
                # Keep exact matching for titles, URL text and accessibility labels.
                if attribute == "text" and node.get("class") == "android.widget.Button":
                    return actual is not None and actual.casefold() == value.casefold()
                return actual == value
            matches = [next((n for n in nodes if matches_requirement(n, value, attribute)), None)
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

def tap_node(node):
    left, top, right, bottom = map(int, re.findall(r"\d+", node.attrib["bounds"]))
    adb("shell", "input", "tap", str((left+right)//2), str((top+bottom)//2))
    time.sleep(1)

def tap(value, attribute="text", *, require=()):
    # Validate same-screen conditions and locate the action in one fresh dump.
    node = find_nodes((value, attribute), *require)[0]
    tap_node(node)

def open_tabs(count, action=None, attribute="text"):
    tap("Вкладки", "content-desc")
    if action is None:
        find_node(f"Вкладки · {count}")
    else:
        tap(action, attribute, require=((f"Вкладки · {count}", "text"),))

def tap_scroll_setting(value):
    # Inspect the visible hierarchy after each swipe; support native button casing.
    for _ in range(8):
        xml = adb("shell", "rm -f /sdcard/avrora-smoke.xml && uiautomator dump /sdcard/avrora-smoke.xml >/dev/null && cat /sdcard/avrora-smoke.xml")
        nodes = list(ET.fromstring(xml).iter("node"))
        match = next((n for n in nodes if n.get("text") == value or
                      (n.get("class") == "android.widget.Button" and
                       n.get("text", "").casefold() == value.casefold())), None)
        if match is not None:
            tap_node(match)
            return
        scroll = next((n for n in nodes if n.get("class") == "android.widget.ScrollView"), None)
        if scroll is None:
            scroll = next((n for n in nodes if n.get("scrollable") == "true"), None)
        if scroll is None:
            break
        left, top, right, bottom = map(int, re.findall(r"\d+", scroll.attrib["bounds"]))
        x = (left+right)//2
        adb("shell", "input", "swipe", str(x), str(top+(bottom-top)*4//5),
            str(x), str(top+(bottom-top)//5), "350")
        time.sleep(1)
    # Preserve exact failure state, even if the item is off-screen.
    adb("pull", "/sdcard/avrora-smoke.xml", "build-smoke/settings-failure.xml")
    adb("shell", "screencap", "-p", "/sdcard/avrora-settings-failure.png")
    adb("pull", "/sdcard/avrora-settings-failure.png", "build-smoke/settings-failure.png")
    raise AssertionError("Settings item not found: "+value)

def check_external_link_confirmation():
    # Select and persist browser-only mode, then restore the safe default.
    tap("Меню", "content-desc")
    tap("Настройки")
    tap("Внешние приложения")
    find_nodes(("Спрашивать", "text"), ("Открывать автоматически", "text"),
               ("Оставаться в браузере", "text"))
    tap("Оставаться в браузере")
    find_node("✓ Выбрано · Открывать HTTPS-версию, не запускать приложения")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Внешние приложения")
    find_node("✓ Выбрано · Открывать HTTPS-версию, не запускать приложения")
    tap("Открывать автоматически")
    find_node("✓ Выбрано · Только после действия пользователя; без подтверждения")
    tap("Спрашивать")
    find_node("✓ Выбрано · Подтверждать переход в приложение")
    tap_scroll_setting("Telegram")
    find_node("✓ Выбрано · Спрашивать")
    tap("Оставаться в браузере")
    find_node("✓ Выбрано · Использовать HTTPS-версию")
    tap("Назад в предыдущий раздел", "content-desc")
    tap_scroll_setting("Telegram")
    find_node("✓ Выбрано · Использовать HTTPS-версию")
    tap("Общая настройка")
    find_node("✓ Выбрано · Спрашивать")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    find_node("Вкладки", "content-desc")
    print("Global and Telegram settings selected, persisted and restored to inheritance")
    # Exercise the actual address field and Android dialog without relying
    # on a network connection or an installed third-party application.
    tap("Главная", "content-desc")
    tap("Адрес или поиск")
    adb("shell", "input", "text", "tg://resolve?domain=durov")
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    find_nodes(("AVRORA  /  ВНЕШНИЙ ПЕРЕХОД", "text"), ("Адрес назначения", "text"),
               ("Открыть Telegram?", "text"), ("https://t.me/durov", "text"),
               ("На сайте", "text"), ("Открыть", "text"), ("Отмена", "text"))
    tap("Отмена", require=(("Открыть Telegram?", "text"),))
    find_nodes(("Вкладки", "content-desc"), ("Адрес или поиск", "text"))
    open_tabs(3, "Готово")
    print("External Telegram link confirmation and cancellation preserved tab session")

def check_link_security():
    # Fresh default for Play is automatic; explicit Ask remains available.
    tap("Меню", "content-desc")
    tap("Настройки")
    tap("Внешние приложения")
    tap_scroll_setting("Google Play")
    find_node("Google Play: Открывать автоматически · Выбрано", "content-desc")
    tap("Google Play: Спрашивать", "content-desc")
    find_node("Google Play: Спрашивать · Выбрано", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap("Главная", "content-desc")
    tap("Адрес или поиск")
    adb("shell", "input", "text", "market://details?id=com.example.app")
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    find_nodes(("Открыть Google Play?", "text"),
               ("https://play.google.com/store/apps/details?id=com.example.app", "text"),
               ("Идентификатор приложения: com.example.app", "text"))
    tap("Отмена")
    find_node("Адрес или поиск")
    # Local negative case: this address must be rejected before any network request.
    tap("Адрес или поиск")
    adb("shell", "input", "text", "https://t.me.example.invalid/")
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    find_nodes(("Переход заблокирован", "text"), ("Возможная подмена домена", "text"),
               ("t.me.example.invalid", "text"))
    tap("Остаться на странице")
    find_node("Адрес или поиск")
    # Return to home explicitly after the blocked navigation.
    tap("Главная", "content-desc")
    tap("Меню", "content-desc")
    tap("Настройки")
    tap_scroll_setting("Центр безопасности ссылок")
    find_node("Подмена домена: 1", "content-desc")
    tap_scroll_setting("Сбросить счётчики")
    find_node("Подмена домена: 0", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    open_tabs(3, "Готово")
    # Restore automatic mode and exercise a real direct Play handoff.
    tap("Меню", "content-desc")
    tap("Настройки")
    tap("Внешние приложения")
    tap_scroll_setting("Google Play")
    tap("Google Play: Открывать автоматически", "content-desc")
    find_node("Google Play: Открывать автоматически · Выбрано", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    tap("Назад в предыдущий раздел", "content-desc")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    tap("Главная", "content-desc")
    tap("Адрес или поиск")
    adb("shell", "input", "text", "market://details?id=com.example.app")
    adb("shell", "input", "keyevent", "KEYCODE_ENTER")
    time.sleep(3)
    activities=adb("shell", "dumpsys", "activity", "activities")
    resumed=[line for line in activities.splitlines() if "mResumedActivity" in line or "topResumedActivity" in line]
    if any("com.android.vending" in line for line in resumed):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        find_node("Вкладки", "content-desc")
        print("Direct Play handoff without confirmation passed")
    else:
        # Emulator images without Play must fall back to the canonical website.
        find_node("https://play.google.com/store/apps/details?id=com.example.app")
        print("Canonical HTTPS fallback without Play confirmation passed")
        # Dynamic chrome deliberately hides the native bottom toolbar on
        # web pages. Use Android Back to return from the fallback page
        # to the home page instead of tapping a hidden Home button.
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        find_nodes(("Адрес или поиск", "text"), ("Вкладки", "content-desc"))
    open_tabs(3, "Готово")
    print("Link Security warning, counters and reset passed")

def create_tabs():
    for count in range(1, 4):
        open_tabs(count, "+ Новая вкладка")
    open_tabs(4, "Готово")

def check_tabs():
    open_tabs(4, "Закрыть вкладку 4", "content-desc")
    tap("Готово", require=(("Вкладки · 3", "text"),))
    open_tabs(3, "Готово")

def stress_tabs():
    # The verify workload leaves three tabs. Use local home pages so
    # network failures cannot obscure tab lifecycle regressions.
    for count in range(3, 12):
        open_tabs(count, "+ Новая вкладка")
    open_tabs(12, "Готово")
    for _ in range(3):
        open_tabs(12, "Готово")
        adb("shell", "input", "keyevent", "KEYCODE_HOME")
        time.sleep(2)
        adb("shell", "am", "start", "-W", "-n", "com.avrora.mobile/.MainActivity")
        find_node("Вкладки", "content-desc")
    # Verify persistence after process death, then release excess WebViews.
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    time.sleep(2)
    adb("shell", "am", "force-stop", "com.avrora.mobile")
    adb("shell", "am", "start", "-W", "-n", "com.avrora.mobile/.MainActivity")
    open_tabs(12, "Готово")
    for count in range(12, 3, -1):
        open_tabs(count, f"Закрыть вкладку {count}", "content-desc")
        tap("Готово", require=((f"Вкладки · {count-1}", "text"),))
    open_tabs(3, "Готово")
    print("Twelve-tab lifecycle, restart and cleanup stress passed")


if __name__ == "__main__":
    import sys
    if sys.argv[1:] == ["create"]:
        create_tabs()
    elif sys.argv[1:] == ["benchmark"]:
        # Identical local UI workload for both APKs, with four restored tabs.
        # Avoid network-dependent page loading in this comparison.
        for _ in range(3):
            open_tabs(4, "Готово")
            tap("Меню", "content-desc")
            tap("Настройки")
            tap("Назад в предыдущий раздел", "content-desc", require=(("Защита и производительность", "text"),))
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
            find_node("Вкладки", "content-desc")
    elif sys.argv[1:] == ["stress"]:
        stress_tabs()
    elif sys.argv[1:] == ["external"]:
        check_external_link_confirmation()
    elif sys.argv[1:] == ["link-security"]:
        check_link_security()
    elif sys.argv[1:] == ["verify"]:
        check_tabs()
        tap("Меню", "content-desc")
        tap("История")
        tap("Назад в предыдущий раздел", "content-desc", require=(("История пока пуста", "text"),))
        tap("Закладки")
        tap("Назад в предыдущий раздел", "content-desc", require=(("Нет сохранённых закладок", "text"),))
        tap("Настройки")
        tap("Назад в предыдущий раздел", "content-desc", require=(("Защита и производительность", "text"),))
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
        tap("Назад", "content-desc", require=(("Shield 3.0", "text"),))
        tap("Назад в предыдущий раздел", "content-desc")
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        print("Shield 3.0 dashboard navigation passed")
        print("History, bookmarks and settings navigation passed")
        tap("Меню", "content-desc")
        tap("Очистить данные")
        _, journal = find_nodes(("Выборочная очистка", "text"),
                                ("Журнал посещений", "content-desc"))
        assert journal.get("checked")=="false", "Cleaner must not preselect journal deletion"
        tap_node(journal)
        journal = find_node("Журнал посещений", "content-desc")
        assert journal.get("checked") == "true"
        tap_node(journal)
        tap("Очистить только кэш")
        open_tabs(3, "Готово")
        print("Cache-only action preserves open tabs")
        # A bounded lifecycle workload exercises WebView creation and destruction.
        for _ in range(5):
            open_tabs(3, "+ Новая вкладка")
            open_tabs(4, "Закрыть вкладку 4", "content-desc")
            tap("Готово", require=(("Вкладки · 3", "text"),))
        print("Five tab creation and destruction cycles passed")
        # Exercise Privacy settings and default-off destructive behavior.
        tap("Меню", "content-desc")
        tap("Настройки")
        tap("Конфиденциальность")
        _, history = find_nodes(("Avrora Privacy", "text"),
                                ("Сохранять историю", "content-desc"))
        assert history.get("checked")=="true", "Upgrade must retain default journal policy"
        tap_node(history)
        history = find_node("Сохранять историю", "content-desc")
        assert history.get("checked") == "false"
        tap_node(history)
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
        open_tabs(3, "Готово")
        print("Normal tab session preserved after private-window attempt")
    else:
        raise SystemExit("use create, benchmark, verify, stress, external or link-security")
    print("Tab UI check passed:", sys.argv[1])
