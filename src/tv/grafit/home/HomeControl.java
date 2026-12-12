package tv.grafit.home;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class HomeControl {
    private static Intent home() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    }

    private static boolean isDefault(Activity host) {
        ResolveInfo result = host.getPackageManager().resolveActivity(home(), PackageManager.MATCH_DEFAULT_ONLY);
        return result != null && result.activityInfo != null
            && host.getPackageName().equals(result.activityInfo.packageName);
    }

    static void chooseDefault(Activity host) {
        if (Build.VERSION.SDK_INT >= 29) {
            RoleManager roles = host.getSystemService(RoleManager.class);
            if (roles != null && roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                try {
                    host.startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
                    return;
                } catch (ActivityNotFoundException | SecurityException ignored) {
                    // Some TV firmwares expose only the settings screen.
                }
            }
        }
        try {
            host.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            message(host, isDefault(host) ? "Графит уже выбран домашним экраном."
                : "Телевизор не открыл выбор домашнего экрана. Проверьте раздел приложений по умолчанию в настройках ТВ.");
        }
    }

    private static Map<String,String> stockHomes(Activity host) {
        PackageManager pm = host.getPackageManager();
        Map<String,String> result = new LinkedHashMap<>();
        for (ResolveInfo home : pm.queryIntentActivities(home(), PackageManager.MATCH_DEFAULT_ONLY)) {
            ApplicationInfo app = home.activityInfo.applicationInfo;
            boolean system = (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean persistent = (app.flags & ApplicationInfo.FLAG_PERSISTENT) != 0;
            if (!system || persistent || app.uid < 10000 || host.getPackageName().equals(app.packageName)) continue;
            String[] shared = pm.getPackagesForUid(app.uid);
            if (shared != null && shared.length == 1) result.put(app.packageName, app.loadLabel(pm).toString());
        }
        return result;
    }

    static void memory(Activity host) {
        if (Build.VERSION.SDK_INT >= 34) {
            message(host, "Эта версия Android самостоятельно управляет памятью других приложений.");
            return;
        }
        if (!isDefault(host)) {
            new AlertDialog.Builder(host).setTitle("Память штатного экрана")
                .setMessage("Сначала выберите Графит домашним экраном, чтобы штатный лаунчер мог уйти в фон.")
                .setPositiveButton("Понятно", null)
                .setNegativeButton("Назад", null).show();
            return;
        }
        Map<String,String> candidates = stockHomes(host);
        if (candidates.isEmpty()) {
            message(host, "На этом телевизоре отдельный штатный лаунчер, доступный для выгрузки, не найден.");
            return;
        }
        List<String> packages = new ArrayList<>(candidates.keySet());
        String[] labels = new String[packages.size()+1];
        labels[0] = "Доверить управление памятью системе";
        String selected = host.getPreferences(0).getString("stockHome", "");
        for (int i=0; i<packages.size(); i++) labels[i+1] = candidates.get(packages.get(i)) + "  ·  " + packages.get(i);
        new AlertDialog.Builder(host).setTitle("Выгружать при запуске Графита")
            .setSingleChoiceItems(labels, packages.indexOf(selected)+1, (dialog, index) -> {
                String pkg = index == 0 ? "" : packages.get(index-1);
                host.getPreferences(0).edit().putString("stockHome", pkg).apply();
                dialog.dismiss();
                if (!pkg.isEmpty() && releaseSaved(host)) Toast.makeText(host,
                    "Запрос отправлен. Телевизор может запустить лаунчер снова.", Toast.LENGTH_LONG).show();
            }).setNegativeButton("Назад", null).show();
    }

    static boolean releaseSaved(Activity host) {
        if (Build.VERSION.SDK_INT >= 34 || !isDefault(host)) return false;
        String selected = host.getPreferences(0).getString("stockHome", "");
        if (selected.isEmpty() || !stockHomes(host).containsKey(selected)) return false;
        try {
            ActivityManager am = (ActivityManager)host.getSystemService(Context.ACTIVITY_SERVICE);
            am.killBackgroundProcesses(selected);
            return true;
        } catch (SecurityException unavailable) {
            host.runOnUiThread(() -> Toast.makeText(host, "Прошивка отклонила запрос на выгрузку.", Toast.LENGTH_SHORT).show());
            return false;
        }
    }

    private static void message(Activity host, String body) {
        new AlertDialog.Builder(host).setMessage(body).setPositiveButton("Понятно", null).show();
    }
}
