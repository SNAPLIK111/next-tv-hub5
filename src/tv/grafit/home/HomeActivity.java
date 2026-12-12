package tv.grafit.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public final class HomeActivity extends Activity {
    static final int PAPER = 0xffededed, INK = 0xff181818, DIM = 0xffa6a6a6;
    private static final int WRAP = -2, FILL = -1;
    private final FrameLayout[] cards = new FrameLayout[4];
    private Apps apps;
    private LinearLayout tiles;
    private float scale;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        immersive();
        applyBrightness();
        apps = new Apps(this);
        scale = Math.min(getResources().getDisplayMetrics().widthPixels / 960f,
                         getResources().getDisplayMetrics().heightPixels / 540f);
        LinearLayout shell = new LinearLayout(this);
        shell.setBackground(new android.graphics.drawable.GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[]{0xff858b91, 0xff525b65}));
        setContentView(shell);

        LinearLayout rail = column();
        rail.setPadding(px(14), px(21), px(14), px(22));
        rail.setBackgroundColor(0xff3d454e);
        shell.addView(rail, new LinearLayout.LayoutParams(px(181), FILL));
        TextView brand = text("Smart TV", 21, PAPER, true);
        decorate(brand, R.drawable.nav_tv, 25);
        brand.setPadding(px(10), 0, 0, 0);
        rail.addView(brand, new LinearLayout.LayoutParams(FILL, px(34)));
        gap(rail, 27);
        TextView home = nav(rail, "Главная", R.drawable.nav_home, true, v -> cards[0].requestFocus());
        TextView library = nav(rail, "Приложения", R.drawable.nav_apps, false, v -> apps.library());
        rail.addView(new Space(this), new LinearLayout.LayoutParams(1, 0, 1));
        TextView setup = nav(rail, "Настройки", R.drawable.nav_settings, false, v -> settings());

        LinearLayout main = column();
        main.setPadding(px(20), px(18), px(28), px(18));
        shell.addView(main, new LinearLayout.LayoutParams(0, FILL, 1));
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        main.addView(bar, new LinearLayout.LayoutParams(FILL, px(34)));
        day = text("", 15, PAPER, false);
        bar.addView(day, new LinearLayout.LayoutParams(0, WRAP, 1));
        TextClock clock = new TextClock(this);
        clock.setFormat12Hour("HH:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextColor(PAPER);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(19));
        bar.addView(clock);

        gap(main, 13);
        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(shape(0xff39444f, 10, 0xff59616a));
        hero.setClipToOutline(true);
        main.addView(hero, new LinearLayout.LayoutParams(FILL, px(212)));
        ImageView lake = new ImageView(this);
        lake.setScaleType(ImageView.ScaleType.CENTER_CROP);
        lake.setImageResource(R.drawable.alpine);
        hero.addView(lake, new FrameLayout.LayoutParams(FILL, FILL));
        LinearLayout copy = column();
        copy.setGravity(Gravity.CENTER_VERTICAL);
        copy.setPadding(px(24), 0, 0, 0);
        copy.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0x880e151d, 0x300e151d, 0x000e151d}));
        hero.addView(copy, new FrameLayout.LayoutParams(FILL, FILL));
        greeting = text("", 16, PAPER, false);
        copy.addView(greeting);
        gap(copy, 8);
        copy.addView(text("Смотрите,\nчто нравится", 31, 0xffffffff, true));
        gap(main, 21);
        main.addView(text("Мои приложения", 19, PAPER, true));
        gap(main, 10);
        LinearLayout row = new LinearLayout(this);
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        main.addView(strip, new LinearLayout.LayoutParams(FILL, px(96)));
        strip.addView(row); tiles = row;
        for (int i = 0; i < cards.length; i++) {
            cards[i] = card(i);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(px(124), FILL);
            if (i > 0) size.leftMargin = px(10);
            row.addView(cards[i], size);
        }
        for (int i = 0; i < cards.length; i++) {
            cards[i].setNextFocusLeftId(i == 0 ? library.getId() : cards[i-1].getId());
            cards[i].setNextFocusRightId(cards[Math.min(3, i+1)].getId());
            cards[i].setNextFocusUpId(home.getId());
            cards[i].setNextFocusDownId(cards[i].getId());
        }
        refreshExtras();
        for (View tab : new View[]{home, library, setup}) tab.setNextFocusRightId(cards[0].getId());
        home.setNextFocusDownId(library.getId());
        library.setNextFocusUpId(home.getId());
        library.setNextFocusDownId(setup.getId());
        setup.setNextFocusUpId(library.getId());
        main.addView(new Space(this), new LinearLayout.LayoutParams(1, 0, 1));
        main.addView(text("ОК   Открыть       Удерживать ОК   Выбрать приложение", 13, PAPER, false));
        int selected = state == null ? 0 : state.getInt("tile", 0);
        cards[selected].requestFocus();
        if (state == null && !getPreferences(0).getString("stockHome", "").isEmpty()) {
            new Thread(() -> HomeControl.releaseSaved(this), "StockHomeRelease").start();
        }
    }

    private TextView day, greeting;

    @Override protected void onResume() {
        super.onResume();
        java.util.Calendar now = java.util.Calendar.getInstance();
        int hour = now.get(java.util.Calendar.HOUR_OF_DAY);
        String[] salutations = {"Доброй ночи", "Доброе утро", "Добрый день", "Добрый вечер"};
        greeting.setText(salutations[hour < 5 ? 0 : hour < 12 ? 1 : hour < 18 ? 2 : 3]);
        String date = new java.text.SimpleDateFormat("EEEE, d MMMM", new java.util.Locale("ru")).format(now.getTime());
        day.setText(Character.toUpperCase(date.charAt(0)) + date.substring(1));
    }

    @Override public void onBackPressed() {
        apps.cancelPending();
        cards[0].requestFocus();
    }

    @Override protected void onPause() {
        apps.cancelPending();
        super.onPause();
    }

    @Override protected void onDestroy() {
        apps.close();
        super.onDestroy();
    }

    private void gap(LinearLayout view, int height) {
        view.addView(new Space(this), new LinearLayout.LayoutParams(1, px(height)));
    }

    private void decorate(TextView label, int icon, int size) {
        android.graphics.drawable.Drawable d = getDrawable(icon).mutate();
        d.setBounds(0, 0, px(size), px(size));
        label.setCompoundDrawables(d, null, null, null);
        label.setCompoundDrawablePadding(px(10));
        label.setGravity(Gravity.CENTER_VERTICAL);
    }

    private TextView nav(LinearLayout rail, String label, int icon, boolean selected, View.OnClickListener action) {
        TextView item = text(label, 15, PAPER, selected);
        item.setId(View.generateViewId());
        item.setFocusable(true);
        item.setPadding(px(10), 0, px(5), 0);
        decorate(item, icon, 20);
        GradientDrawable idle = shape(selected ? 0xff626c76 : 0x00000000, 7, 0x00000000);
        GradientDrawable active = shape(0xff667381, 7, 0xfff1f3f5);
        item.setBackground(idle);
        item.setOnFocusChangeListener((v, focus) -> item.setBackground(focus ? active : idle));
        item.setOnClickListener(action);
        rail.addView(item, new LinearLayout.LayoutParams(FILL, px(42)));
        gap(rail, 4);
        return item;
    }

    private FrameLayout card(int slot) {
        int[] fills = {0xff284f79, 0xff303840, 0xffe6e8eb, 0xff3f5362};
        int[] inks = {0xfff8fbff, 0xfff1cf80, 0xffed252b, 0xffc7e8dc};
        FrameLayout card = new FrameLayout(this);
        card.setFocusable(true);
        card.setId(View.generateViewId());
        card.setContentDescription(Apps.NAMES[slot]);
        GradientDrawable idle = shape(fills[slot], 9, 0x308b969f);
        GradientDrawable active = shape(fills[slot], 9, 0xffffffff);
        active.setStroke(px(3), 0xffffffff);
        card.setBackground(idle);
        card.setOnFocusChangeListener((v, focus) -> card.setBackground(focus ? active : idle));
        Symbol icon = new Symbol(this, slot, inks[slot]);
        icon.setInk(inks[slot], fills[slot]);
        FrameLayout.LayoutParams mark = new FrameLayout.LayoutParams(px(43), px(34), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        mark.topMargin = px(15);
        card.addView(icon, mark);
        TextView label = text(Apps.NAMES[slot], 15, slot == 2 ? INK : PAPER, true);
        label.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams caption = new FrameLayout.LayoutParams(FILL, WRAP, Gravity.BOTTOM);
        caption.bottomMargin = px(12);
        card.addView(label, caption);
        card.setOnClickListener(v -> apps.open(slot));
        card.setOnLongClickListener(v -> { apps.choose(slot); return true; });
        return card;
    }

    void refreshExtras() {
        while (tiles.getChildCount() > 4) tiles.removeViewAt(4);
        extra("HDMI", "▣", v -> inputs(), null);
        extra("Файлы", "▤", v -> apps.files(), null);
        int count = getPreferences(0).getInt("extraCount", 0);
        for (int i=0; i<count; i++) {
            final int index=i;
            extra(getPreferences(0).getString("extraLabel"+i,"Приложение"), "▦", v -> apps.openExtra(index), v -> { apps.editExtra(index); return true; });
        }
        extra("Добавить", "+", v -> apps.editExtra(-1), null);
        cards[3].setNextFocusRightId(tiles.getChildAt(4).getId());
    }
    private void extra(String name, String symbol, View.OnClickListener click, View.OnLongClickListener hold) {
        TextView tile = text(symbol+"\n"+name, 15, PAPER, true);
        tile.setGravity(Gravity.CENTER); tile.setMaxLines(3); tile.setFocusable(true); tile.setId(View.generateViewId());
        tile.setBackground(shape(0xff3f5362,9,0x308b969f));
        tile.setOnFocusChangeListener((v,f) -> tile.setBackground(shape(0xff3f5362,9,f?0xffffffff:0x308b969f)));
        tile.setOnClickListener(click); if(hold!=null) tile.setOnLongClickListener(hold);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(px(124),FILL); lp.leftMargin=px(10); tiles.addView(tile,lp);
    }
    private void inputs() {
        android.media.tv.TvInputManager manager = (android.media.tv.TvInputManager)getSystemService(TV_INPUT_SERVICE);
        java.util.List<android.media.tv.TvInputInfo> list = new java.util.ArrayList<>();
        if(manager!=null) for(android.media.tv.TvInputInfo info:manager.getTvInputList()) if(info.isPassthroughInput()) list.add(info);
        if(list.isEmpty()) { new AlertDialog.Builder(this).setMessage("Прошивка не предоставляет HDMI через Android TV Input API. Используйте кнопку Source на пульте.").setPositiveButton("OK",null).show(); return; }
        String[] names=new String[list.size()]; for(int i=0;i<names.length;i++) names[i]=list.get(i).loadLabel(this).toString();
        new AlertDialog.Builder(this).setTitle("Входы телевизора").setItems(names,(d,i)-> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, android.media.tv.TvContract.buildChannelUriForPassthroughInput(list.get(i).getId()))); }
            catch(RuntimeException e) { Toast.makeText(this,"Прошивка не разрешает переключение входа",Toast.LENGTH_LONG).show(); }
        }).setNegativeButton("Назад",null).show();
    }
    private void settings() {
        new AlertDialog.Builder(this).setTitle("Настройки Графита")
            .setItems(new String[]{"Звук", "HDMI и HDMI-CEC", "Приложения и плитки", "Память штатного экрана", "Об устройстве", "Яркость интерфейса"}, (d,i)-> {
                if(i==0) adjust(false); else if(i==1) new AlertDialog.Builder(this).setTitle("HDMI-CEC").setMessage("Автопереключение при включении PlayStation выполняет прошивка ТВ через HDMI-CEC. Включите HDMI Device Link на консоли и CEC на телевизоре. Графит не имеет системного разрешения управлять CEC.").setPositiveButton("Входы",(x,y)->inputs()).setNegativeButton("Назад",null).show();
                else if(i==2) apps.editExtra(-1); else if(i==3) HomeControl.memory(this);
                else if(i==4) new AlertDialog.Builder(this).setTitle("Об устройстве").setMessage(android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+"\nAndroid "+android.os.Build.VERSION.RELEASE+"\nГрафит 1.2").setPositiveButton("OK",null).show(); else adjust(true);
            }).setNegativeButton("Закрыть",null).show();
    }
    private void adjust(boolean brightness) {
        android.media.AudioManager audio=(android.media.AudioManager)getSystemService(AUDIO_SERVICE);
        SeekBar bar=new SeekBar(this); bar.setMax(brightness?100:audio.getStreamMaxVolume(3));
        bar.setProgress(brightness?getPreferences(0).getInt("brightness",100):audio.getStreamVolume(3));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){} public void onProgressChanged(SeekBar b,int n,boolean user){if(!user)return; if(brightness){getPreferences(0).edit().putInt("brightness",n).apply(); applyBrightness();}else audio.setStreamVolume(3,n,0);}});
        new AlertDialog.Builder(this).setTitle(brightness?"Яркость окна Графита":"Громкость").setView(bar).setPositiveButton("Готово",null).show();
    }
    private void applyBrightness(){ android.view.WindowManager.LayoutParams p=getWindow().getAttributes(); int n=getPreferences(0).getInt("brightness",100); p.screenBrightness=n==100?-1f:Math.max(.05f,n/100f); getWindow().setAttributes(p); }

    private void developer() {
        LinearLayout panel = new LinearLayout(this);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(px(20), px(12), px(20), px(6));
        ImageView code = new ImageView(this);
        code.setImageResource(R.drawable.adb_guide);
        code.setContentDescription("QR-код официальной инструкции Сбера по ADB");
        panel.addView(code, new LinearLayout.LayoutParams(px(108), px(108)));
        TextView steps = text("Отладка ADB на Салют ТВ со StarOS 1.71 и новее\n\n1. Откройте Studio на телефоне под тем же Сбер ID, что и на ТВ.\n2. В настройках сервисов выберите SmartApp → Мои устройства. Добавьте ID из раздела «Об устройстве» и включите ADB.\n3. Перезагрузите телевизор.\n\nНаведите камеру на QR-код для инструкции Сбера.", 14, PAPER, false);
        steps.setPadding(px(16), 0, 0, 0);
        panel.addView(steps, new LinearLayout.LayoutParams(0, WRAP, 1));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        new AlertDialog.Builder(this).setTitle("Режим разработчика").setView(scroll)
            .setPositiveButton("Параметры разработчика", (d, w) -> system(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "Прошивка скрывает параметры разработчика. Для ADB воспользуйтесь инструкцией Сбера."))
            .setNeutralButton("Об устройстве", (d, w) -> system(Settings.ACTION_DEVICE_INFO_SETTINGS, "Откройте «Об устройстве» в настройках телевизора."))
            .setNegativeButton("Закрыть", null).show();
    }

    private void system(String action, String unavailable) {
        try { startActivity(new Intent(action)); }
        catch (ActivityNotFoundException | SecurityException ex) {
            new AlertDialog.Builder(this).setMessage(unavailable).setPositiveButton("Понятно", null).show();
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        for (int i = 0; i < cards.length; i++) if (cards[i].hasFocus()) state.putInt("tile", i);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) immersive();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private int px(float n) { return Math.round(n * scale); }
    private LinearLayout column() {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }
    private TextView text(String value, int size, int color, boolean medium) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(color);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        v.setIncludeFontPadding(false);
        return v;
    }
    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(px(radius));
        bg.setStroke(Math.max(1, px(1)), stroke);
        return bg;
    }
}
