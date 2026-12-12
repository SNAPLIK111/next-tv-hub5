package tv.grafit.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class Apps {
    static final String[] NAMES = {"VK Видео", "Zona", "YouTube", "HAPP (VPN)"};
    private static final String[][] PACKAGES = {
        {"com.vk.tv", "com.vk.vkvideo"}, {"mobi.zona"},
        {"com.google.android.youtube.tv", "com.google.android.youtube"}, {"com.happproxy"}
    };
    private static final String[][] LABELS = {
        {"vk видео", "vk video", "vk видео для android tv"}, {"zona", "зона", "zona tv"},
        {"youtube", "youtube for android tv"}, {"happ", "happ - proxy utility", "happ proxy utility"}
    };
    private final Activity host;
    private final PackageManager pm;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Intent[] cached = new Intent[NAMES.length];
    private int generation;

    Apps(Activity host) {
        this.host = host;
        pm = host.getPackageManager();
    }

    void open(int slot) {
        int request = ++generation;
        if (cached[slot] != null && start(cached[slot])) return;
        cached[slot] = null;
        worker.execute(() -> {
            List<Intent> matches = resolve(slot);
            host.runOnUiThread(() -> {
                if (request != generation || !host.hasWindowFocus()) return;
                for (Intent match : matches) {
                    if (start(match)) {
                        cached[slot] = match;
                        return;
                    }
                }
                missing(slot);
            });
        });
    }

    private List<Intent> resolve(int slot) {
        List<Intent> matches = new ArrayList<>();
        String saved = host.getPreferences(0).getString("app" + slot, "");
        if (!saved.isEmpty()) findLaunchers(saved, matches);
        for (String pkg : PACKAGES[slot]) if (!pkg.equals(saved)) findLaunchers(pkg, matches);
        if (!matches.isEmpty()) return matches;
        for (Map.Entry<String, String> app : choices().entrySet()) {
            String label = app.getValue().trim().toLowerCase(Locale.ROOT);
            for (String alias : LABELS[slot]) {
                if (alias.equals(label)) {
                    findLaunchers(app.getKey(), matches);
                    break;
                }
            }
        }
        return matches;
    }

    private void missing(int slot) {
        new AlertDialog.Builder(host).setTitle(NAMES[slot])
            .setMessage("Не удалось открыть приложение. Установите его ТВ-версию или выберите уже установленное приложение для этой плитки.")
            .setPositiveButton("Выбрать приложение", (d, w) -> choose(slot))
            .setNegativeButton("Закрыть", null).show();
    }

    private void findLaunchers(String pkg, List<Intent> found) {
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(pkg);
            List<ResolveInfo> matches = pm.queryIntentActivities(query, 0);
            for (ResolveInfo item : matches) {
                if (!item.activityInfo.exported) continue;
                Intent intent = new Intent(query).setComponent(new ComponentName(pkg, item.activityInfo.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                found.add(intent);
            }
        }
    }

    private boolean start(Intent intent) {
        try {
            host.startActivity(intent);
            return true;
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    void cancelPending() { generation++; }
    void close() {
        cancelPending();
        worker.shutdownNow();
    }

    private Map<String, String> choices() {
        Map<String, String> apps = new LinkedHashMap<>();
        for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo app : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category), 0)) {
                String pkg = app.activityInfo.packageName;
                if (app.activityInfo.exported && !pkg.equals(host.getPackageName()) && !apps.containsKey(pkg)) {
                    apps.put(pkg, app.loadLabel(pm).toString());
                }
            }
        }
        return apps;
    }

    private void save(int slot, String pkg) {
        host.getPreferences(0).edit().putString("app" + slot, pkg).apply();
    }

    void choose(int slot) {
        int request = ++generation;
        worker.execute(() -> {
            List<Map.Entry<String, String>> apps = new ArrayList<>(choices().entrySet());
            java.util.Collections.sort(apps, (a, b) -> a.getValue().compareToIgnoreCase(b.getValue()));
            host.runOnUiThread(() -> {
                if (request == generation && !host.isFinishing()) showChoices(slot, apps);
            });
        });
    }

    private void showChoices(int slot, List<Map.Entry<String, String>> apps) {
        String[] items = new String[apps.size() + 1];
        items[0] = "Определять автоматически";
        for (int i = 0; i < apps.size(); i++) items[i + 1] = apps.get(i).getValue();
        new AlertDialog.Builder(host).setTitle("Приложение для " + NAMES[slot])
            .setItems(items, (d, i) -> {
                save(slot, i == 0 ? "" : apps.get(i - 1).getKey());
                cached[slot] = null;
                Toast.makeText(host, "Плитка сохранена", Toast.LENGTH_SHORT).show();
            }).setNegativeButton("Отмена", null).show();
    }
    void library() { pick((pkg,label)->launchPackage(pkg)); }
    interface Pick { void selected(String pkg,String label); }
    void pick(Pick callback) {
        worker.execute(()-> { List<Map.Entry<String,String>> entries=new ArrayList<>(choices().entrySet());
            java.util.Collections.sort(entries,(a,b)->a.getValue().compareToIgnoreCase(b.getValue()));
            String[] labels=new String[entries.size()]; for(int i=0;i<labels.length;i++) labels[i]=entries.get(i).getValue();
            host.runOnUiThread(()-> {if(!host.isFinishing()) new AlertDialog.Builder(host).setTitle("Выберите приложение").setItems(labels,(d,i)->callback.selected(entries.get(i).getKey(),entries.get(i).getValue())).setNegativeButton("Назад",null).show();}); });
    }
    void launchPackage(String pkg) { List<Intent> found=new ArrayList<>(); findLaunchers(pkg,found); for(Intent i:found) if(start(i))return; Toast.makeText(host,"Приложение недоступно",Toast.LENGTH_SHORT).show(); }
    void openExtra(int index){launchPackage(host.getPreferences(0).getString("extraPkg"+index,""));}
    void editExtra(int index){pick((pkg,label)->{android.content.SharedPreferences prefs=host.getPreferences(0); int count=prefs.getInt("extraCount",0); int slot=index<0?count:index; prefs.edit().putString("extraPkg"+slot,pkg).putString("extraLabel"+slot,label).putInt("extraCount",index<0?count+1:count).apply(); ((HomeActivity)host).refreshExtras();});}
    void files(){
        String saved=host.getPreferences(0).getString("fileManager", "");
        if(!saved.isEmpty()){launchPackage(saved);return;}
        for(Map.Entry<String,String> e:choices().entrySet()){String l=(e.getKey()+" "+e.getValue()).toLowerCase(Locale.ROOT); if(l.contains("filemanager")||l.contains("file manager")||l.contains("файлов")||l.contains("documentsui")||l.contains("проводник")){launchPackage(e.getKey());return;}}
        Intent browse=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        if(start(browse))return;
        pick((pkg,label)->{host.getPreferences(0).edit().putString("fileManager",pkg).apply();launchPackage(pkg);});
    }
}
