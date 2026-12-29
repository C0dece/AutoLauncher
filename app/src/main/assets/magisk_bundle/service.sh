#!/system/bin/sh
# Runs at late_start service stage (Magisk)
until [ "$(getprop sys.boot_completed)" = "1" ]; do
  sleep 2
done

# Включаем RRO-оверлей с нативным резервом 58dp справа и 34dp сверху.
cmd overlay enable com.autolauncher.overlay.nostatusbar 2>/dev/null || true

# Защита процесса AutoLauncher от выгрузки по OOM (аналог skipkillapp.prop: com.android.launcher8 = -14).
sleep 5
PID="$(pidof com.autolauncher 2>/dev/null)"
if [ -n "$PID" ]; then
  echo -1000 > "/proc/$PID/oom_score_adj" 2>/dev/null || true
fi

# Примечание: подавление системной шторки (cmd statusbar disable-for-setup true/false)
# теперь управляется динамически из AutoLauncher, чтобы можно было в любой момент
# переключиться на оригинальную шторку Teyes (SystemUI_2) без перезагрузки.
