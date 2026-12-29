package ru.rolyc.sadhana;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Главный экран: список отчётов + экспорт/импорт файла. */
public class MainActivity extends Activity {

    private static final int REQ_EXPORT = 1001;
    private static final int REQ_IMPORT = 1002;
    private static final int REQ_NOTIFY_PERMISSION = 1003;
    private static final int MAX_IMPORT_CHARS = 20 * 1024 * 1024;

    private ReportsDb db;
    private ReportAdapter adapter;
    private ListView list;
    private TextView empty;
    private TextView summary;

    private final SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat human = new SimpleDateFormat("d MMMM yyyy", new Locale("ru", "RU"));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = new ReportsDb(this);
        list = (ListView) findViewById(R.id.list);
        empty = (TextView) findViewById(R.id.empty);
        summary = (TextView) findViewById(R.id.summary);

        adapter = new ReportAdapter(this);
        list.setAdapter(adapter);

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Report r = adapter.getItem(position);
                if (r != null) openEditor(r.date);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                Report r = adapter.getItem(position);
                if (r == null) return false;
                confirmDelete(r);
                return true;
            }
        });

        Button add = (Button) findViewById(R.id.btnAdd);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openEditor(today());
            }
        });

        View settings = findViewById(R.id.btnSettings);
        settings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showReminderDialog();
            }
        });

        View menu = findViewById(R.id.btnMenu);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenuDialog();
            }
        });

        View donate = findViewById(R.id.btnDonate);
        donate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDonatePage();
            }
        });

        View stats = findViewById(R.id.btnStats);
        stats.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, StatsActivity.class));
            }
        });

        ReminderScheduler.apply(this);
        Notifications.ensureChannel(this);

        // Панель кнопок не должна уходить под системную навигацию
        NavInsets.applyBottomInset(findViewById(R.id.bottomBar));

        refresh();
    }

    // ---------------- меню (шестерёнка) ----------------

    /** Меню: версия приложения, проверка обновлений, удаление всех записей. */
    private void showMenuDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_menu, null);
        TextView version = (TextView) content.findViewById(R.id.tvMenuVersion);
        version.setText("Установлена версия " + currentVersionName());

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(R.string.menu_title)
                .setView(content)
                .setNegativeButton("Закрыть", null)
                .create();

        content.findViewById(R.id.btnMenuUpdates).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                checkForUpdates();
            }
        });
        content.findViewById(R.id.btnMenuTheme).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showThemeDialog();
            }
        });
        content.findViewById(R.id.btnMenuExport).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                startExport();
            }
        });
        content.findViewById(R.id.btnMenuImport).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                startImport();
            }
        });
        content.findViewById(R.id.btnMenuDeleteAll).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                confirmDeleteAll();
            }
        });
        dlg.show();
    }

    private void showThemeDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.menu_theme)
                .setSingleChoiceItems(ThemeManager.THEME_NAMES, ThemeManager.theme(this),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                boolean changed = ThemeManager.theme(MainActivity.this) != which;
                                ThemeManager.setTheme(MainActivity.this, which);
                                dialog.dismiss();
                                if (changed) recreate();
                            }
                        })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private String currentVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    /** Запрос к GitHub в фоновом потоке; ответ показываем на экране. */
    private void checkForUpdates() {
        final String current = currentVersionName();
        final AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle(R.string.update_title)
                .setMessage("Запрашиваю номер последней версии на GitHub…")
                .setCancelable(true)
                .create();
        progress.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                final UpdateChecker.Result result = UpdateChecker.fetchLatest();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) return;
                        progress.dismiss();
                        showUpdateResult(result, current);
                    }
                });
            }
        }, "update-check").start();
    }

    private void showUpdateResult(UpdateChecker.Result result, String current) {
        if (!result.isOk()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.update_title)
                    .setMessage(result.error
                            + "\n\nПроверить можно вручную: открыть страницу релизов в браузере?")
                    .setNegativeButton("Закрыть", null)
                    .setPositiveButton("Открыть", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            openUrl("https://github.com/Snickser/sadhana/releases/latest");
                        }
                    })
                    .show();
            return;
        }

        String remote = VersionCheck.tagToVersion(result.tag);
        if (VersionCheck.isNewer(remote, current)) {
            new AlertDialog.Builder(this)
                    .setTitle("Есть новая версия")
                    .setMessage("Установлена " + current + ", на GitHub уже " + remote
                            + ".\n\nСкачать и установить можно по кнопке ниже — файл откроется "
                            + "в браузере, установка поверх сохранит базу.")
                    .setNegativeButton("Позже", null)
                    .setPositiveButton("Скачать", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            openUrl(result.pageUrl != null ? result.pageUrl
                                    : "https://github.com/Snickser/sadhana/releases/latest");
                        }
                    })
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.update_title)
                    .setMessage("Обновлений нет: установлена последняя версия " + current + ".")
                    .setNeutralButton("GitHub", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            openUrl("https://github.com/Snickser/sadhana");
                        }
                    })
                    .setPositiveButton("ОК", null)
                    .show();
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            new AlertDialog.Builder(this)
                    .setTitle("Ссылка")
                    .setMessage("Не удалось открыть браузер.\n\n" + url)
                    .setPositiveButton("ОК", null)
                    .show();
        }
    }

    private void confirmDeleteAll() {
        final int total = db.count();
        if (total == 0) {
            Toast.makeText(this, "База уже пуста", Toast.LENGTH_SHORT).show();
            return;
        }
        String word = total == 1 ? "отчёт" : (total < 5 ? "отчёта" : "отчётов");

        View content = getLayoutInflater().inflate(R.layout.dialog_confirm_delete, null);
        TextView message = (TextView) content.findViewById(R.id.tvDeleteAllMessage);
        message.setText("Будет удалено " + total + " " + word + " — вся база целиком.\n\n"
                + "Действие необратимо: восстановить можно только из файла копии. "
                + "Если копии нет, сделайте её кнопкой «Копия».");

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Удалить все записи?")
                .setView(content)
                .create();

        content.findViewById(R.id.btnDeleteAllConfirm).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                confirmDeleteAllFinal(total);
            }
        });
        content.findViewById(R.id.btnDeleteAllBackup).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                startExport();
            }
        });
        content.findViewById(R.id.btnDeleteAllCancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });

        dlg.show();
    }

    /**
     * Второе подтверждение — на случай, если «Удалить всё» нажали случайно.
     * Только после него данные действительно стираются.
     */
    private void confirmDeleteAllFinal(int total) {
        String word = total == 1 ? "отчёт" : (total < 5 ? "отчёта" : "отчётов");

        View content = getLayoutInflater().inflate(R.layout.dialog_confirm_final, null);
        TextView message = (TextView) content.findViewById(R.id.tvFinalMessage);
        message.setText("Точно уверены? Пропадут все " + total + " " + word
                + " — круги, чтение, служение, заметки.\n\n"
                + "Вернуть их сможет только файл копии.");

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Точно уверены?")
                .setView(content)
                .create();

        content.findViewById(R.id.btnFinalConfirm).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                int deleted = db.deleteAll();
                refresh();
                Toast.makeText(MainActivity.this,
                        "Удалено записей: " + deleted, Toast.LENGTH_LONG).show();
            }
        });
        content.findViewById(R.id.btnFinalCancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });

        dlg.show();
    }

    // ---------------- донат ----------------

    /** Страница сбора средств. Открывается в браузере, ничего не отправляет из приложения. */
    public static final String DONATE_URL = "https://yoomoney.ru/fundraise/1HM6IRLA8V7.260510";

    private void openDonatePage() {
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(DONATE_URL));
        try {
            startActivity(i);
        } catch (Exception e) {
            // браузера нет или ссылку некому открыть — показываем адрес, чтобы скопировать
            new AlertDialog.Builder(this)
                    .setTitle("Поддержать проект")
                    .setMessage("Не удалось открыть браузер.\n\nАдрес страницы:\n" + DONATE_URL)
                    .setPositiveButton("ОК", null)
                    .show();
        }
    }

    // ---------------- напоминание ----------------

    private void showReminderDialog() {
        final View content = getLayoutInflater().inflate(R.layout.dialog_reminder, null);
        final CheckBox enabled = (CheckBox) content.findViewById(R.id.cbReminderEnabled);
        final Button timeBtn = (Button) content.findViewById(R.id.btnReminderTime);
        final TextView hint = (TextView) content.findViewById(R.id.tvReminderHint);

        final int[] time = {ReminderPrefs.hour(this), ReminderPrefs.minute(this)};
        enabled.setChecked(ReminderPrefs.enabled(this));
        timeBtn.setText(ReminderTime.label(time[0], time[1]));
        updateHint(hint, enabled.isChecked(), time[0], time[1]);

        enabled.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                updateHint(hint, enabled.isChecked(), time[0], time[1]);
            }
        });

        timeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                        time[0] = hourOfDay;
                        time[1] = minute;
                        timeBtn.setText(ReminderTime.label(time[0], time[1]));
                        updateHint(hint, enabled.isChecked(), time[0], time[1]);
                    }
                }, time[0], time[1], true).show();
            }
        });

        new AlertDialog.Builder(this)
                .setTitle("Напоминание")
                .setView(content)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        ReminderPrefs.save(MainActivity.this, enabled.isChecked(), time[0], time[1]);
                        ReminderScheduler.apply(MainActivity.this);
                        if (enabled.isChecked()) {
                            askNotificationPermission();
                            toastReminderOn(time[0], time[1]);
                        } else {
                            Notifications.clear(MainActivity.this);
                            Toast.makeText(MainActivity.this, "Напоминание выключено",
                                    Toast.LENGTH_SHORT).show();
                        }
                        refresh();
                    }
                })
                .show();
    }

    private void updateHint(TextView hint, boolean on, int hour, int minute) {
        if (!on) {
            hint.setText("Уведомление приходить не будет.");
            return;
        }
        String label = ReminderTime.label(hour, minute);
        hint.setText("Каждый день в " + label + ". Если отчёт за день уже заполнен, "
                + "уведомление об этом и скажет.");
    }

    private void toastReminderOn(int hour, int minute) {
        Toast.makeText(this, "Напоминание в " + ReminderTime.label(hour, minute) + " каждый день",
                Toast.LENGTH_LONG).show();
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_NOTIFY_PERMISSION) return;
        boolean granted = grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED;
        if (!granted) {
            new AlertDialog.Builder(this)
                    .setTitle("Уведомления запрещены")
                    .setMessage("Напоминание настроено, но Android не покажет уведомление, "
                            + "пока вы не разрешите уведомления для приложения в настройках.")
                    .setPositiveButton("ОК", null)
                    .show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Приложение открыли — напоминание больше не висит в шторке.
        Notifications.clear(this);
        refresh();
    }

    // ---------------- список ----------------

    private void refresh() {
        List<Report> reports = db.all();
        adapter.setData(reports);
        empty.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);
        summary.setText(summaryLine(reports));
    }

    private String summaryLine(List<Report> reports) {
        if (reports.isEmpty()) {
            return "База пуста. Заполните первый отчёт — данные останутся только на телефоне.";
        }
        Calendar border = Calendar.getInstance();
        border.add(Calendar.DAY_OF_YEAR, -6);
        String borderIso = iso.format(border.getTime());
        String todayIso = today();

        int week = 0;
        int weekRounds = 0;
        int weekWake = 0;
        for (int i = 0; i < reports.size(); i++) {
            Report r = reports.get(i);
            if (r.date.compareTo(borderIso) >= 0 && r.date.compareTo(todayIso) <= 0) {
                week++;
                weekRounds += r.rounds;
                if (r.wakeEarly) weekWake++;
            }
        }
        int avg = week > 0 ? Math.round((float) weekRounds / week) : 0;
        return "Всего отчётов: " + reports.size()
                + " · за 7 дней: " + week
                + " · среднее кругов: " + avg
                + " · подъём до 5:00: " + weekWake + " дн.";
    }

    private void openEditor(String date) {
        Intent i = new Intent(this, EditActivity.class);
        i.putExtra(EditActivity.EXTRA_DATE, date);
        startActivity(i);
    }

    private void confirmDelete(final Report r) {
        new AlertDialog.Builder(this)
                .setTitle("Удалить отчёт?")
                .setMessage(human.format(safeDate(r.date)) + "\nВосстановить можно только из файла резервной копии.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        db.delete(r.date);
                        refresh();
                        Toast.makeText(MainActivity.this, "Отчёт удалён", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    // ---------------- экспорт ----------------

    private void startExport() {
        if (db.count() == 0) {
            Toast.makeText(this, "Нечего экспортировать — база пуста", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "sadhana-" + today() + ".json");
        try {
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            showError("Нет файлового менеджера для сохранения файла.\n" + e.getMessage());
        }
    }

    private void doExport(Uri uri) {
        List<Report> reports = db.all();
        String json = ReportJson.toJson(reports, System.currentTimeMillis());
        OutputStream out = null;
        try {
            out = getContentResolver().openOutputStream(uri, "wt");
            if (out == null) throw new IOException("провайдер не дал поток записи");
            out.write(json.getBytes("UTF-8"));
            out.flush();
            Toast.makeText(this, "Экспортировано отчётов: " + reports.size(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            showError("Не удалось записать файл: " + e.getMessage());
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    // ---------------- импорт ----------------

    private void startImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            showError("Нет файлового менеджера для выбора файла.\n" + e.getMessage());
        }
    }

    private void doImport(Uri uri) {
        final AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle("Импорт")
                .setMessage("Чтение и сохранение отчётов…")
                .setCancelable(false).create();
        progress.show();
        final ReportsDb importDb = new ReportsDb(getApplicationContext());
        new Thread(new Runnable() {
            @Override public void run() {
                int[] counts = null;
                String error = null;
                try {
                    List<Report> reports = ReportJson.fromJson(readAll(uri));
                    counts = importDb.importAll(reports);
                } catch (Exception e) {
                    error = "Не удалось импортировать файл: " + e.getMessage();
                } finally {
                    importDb.close();
                }
                final int[] result = counts;
                final String failure = error;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        progress.dismiss();
                        refresh();
                        if (failure != null) {
                            showError(failure);
                            return;
                        }
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Импорт завершён")
                                .setMessage("Добавлено: " + result[0] + "\nОбновлено: " + result[1]
                                        + "\nПропущено (локальная запись свежее): " + result[2]
                                        + "\n\nВсего в базе: " + db.count())
                                .setPositiveButton("ОК", null).show();
                    }
                });
            }
        }, "sadhana-import").start();
    }

    private String readAll(Uri uri) throws IOException {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("провайдер не дал поток чтения");
        BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[8192];
        try {
            int n;
            while ((n = br.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() > MAX_IMPORT_CHARS) throw new IOException("файл слишком большой");
            }
        } finally {
            br.close();
        }
        return sb.toString();
    }

    // ---------------- служебное ----------------

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) doExport(uri);
        else if (requestCode == REQ_IMPORT) doImport(uri);
    }

    private String today() {
        return iso.format(new Date());
    }

    private Date safeDate(String isoDate) {
        try {
            Date d = iso.parse(isoDate);
            return d != null ? d : new Date();
        } catch (Exception e) {
            return new Date();
        }
    }

    private void showError(String msg) {
        new AlertDialog.Builder(this)
                .setTitle("Ошибка")
                .setMessage(msg)
                .setPositiveButton("ОК", null)
                .show();
    }
}
