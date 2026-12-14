// SPDX-License-Identifier: GPL-3.0-or-later
package dev.kisstab;

import android.accessibilityservice.AccessibilityService;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class Overview extends Activity {
    private static final int ID=0x115001, RECENT=0, ALL=1, FOCUS=2;
    public static AccessibilityService service;
    public static void menu(Menu m) {
        m.add(0,ID,0,"Recent apps & split screen");
        m.add(0,ID+1,0,"Focus apps");
    }
    public static boolean select(Activity a, MenuItem item) {
        int id=item.getItemId();
        if(id!=ID && id!=ID+1) return false;
        a.startActivity(new Intent(a,Overview.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
            Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("focus",id!=ID));
        return true;
    }
    private static final int INK=0xff101922, CARD=0xff1e2e3c, WHITE=0xfff1f6fc,
        MUTED=0xffbdcbd8, MINT=0xff86ebcf;
    private LinearLayout root,tabs;
    private TextView note, memory;
    private EditText search;
    private ListView list;
    private SharedPreferences prefs;
    private Set<String> focus;
    private final ArrayList<Entry> rows=new ArrayList<>();
    private Map<String,Entry> apps=new LinkedHashMap<>();
    private List<String> recent=Collections.emptyList();
    private boolean usage,loaded;
    private int mode,generation;
    private String first;
    private final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();

    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int c){
        GradientDrawable g=new GradientDrawable(); g.setColor(c);g.setCornerRadius(dp(14));return g;
    }
    private TextView text(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL); t.setPadding(dp(8),dp(5),dp(8),dp(5));return t;
    }
    private TextView button(String s,View.OnClickListener action){
        TextView t=text(s,15,MINT);t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER);
        t.setBackground(bg(CARD));t.setFocusable(true);t.setOnClickListener(action);return t;
    }
    private void equal(LinearLayout l,View v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),dp(3),dp(2),dp(3));l.addView(v,p);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("tab-focus",MODE_PRIVATE);
        focus=new HashSet<>(prefs.getStringSet("apps",Collections.emptySet()));
        mode=state==null?(getIntent().getBooleanExtra("focus",false)?FOCUS:RECENT):state.getInt("mode");
        if(state!=null)first=state.getString("first");
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(INK);
        root.setOnApplyWindowInsetsListener((v,i)->{
            int pad=dp(12);
            v.setPadding(pad+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop()+dp(4),
                pad+i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom()+dp(4));return i;});
        LinearLayout header=new LinearLayout(this);
        header.addView(text("KISS Tab",21,WHITE));
        memory=text("",12,MUTED);memory.setGravity(Gravity.CENTER);header.addView(memory,new LinearLayout.LayoutParams(0,-1,1));
        header.addView(button("Close menu",v->finish()));root.addView(header);
        tabs=new LinearLayout(this);root.addView(tabs);
        String[] titles={"Recent","All apps","Focus"};
        for(int i=0;i<3;i++){final int pos=i;equal(tabs,button(titles[i],v->{mode=pos;search.setText("");refresh();list.setSelection(0);}));}
        search=new EditText(this);search.setSingleLine(true);search.setHint("Find an app");search.setTextColor(WHITE);search.setHintTextColor(MUTED);
        search.setTextSize(16);search.setMinHeight(dp(48));root.addView(search);
        note=text("Loading apps…",14,MUTED);root.addView(note);
        list=new ListView(this);list.setDividerHeight(dp(5));list.setAdapter(adapter);
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bar=new LinearLayout(this);
        equal(bar,button("Close tasks",v->tasks()));
        equal(bar,button("Split screen",v->splitHelp()));
        equal(bar,button("Options",v->options()));
        root.addView(bar);
        setContentView(root);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence a,int b,int c,int d){}
            public void onTextChanged(CharSequence a,int b,int c,int d){refresh();}
            public void afterTextChanged(android.text.Editable a){}
        });
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN |
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);first=null;mode=i.getBooleanExtra("focus",false)?FOCUS:RECENT;search.setText("");refresh();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putInt("mode",mode);b.putString("first",first);
    }
    @Override protected void onDestroy(){generation++;worker.shutdownNow();super.onDestroy();}
    private static final class Entry {
        final String pkg,name; final ResolveInfo info;
        Entry(ResolveInfo r,PackageManager pm){info=r;pkg=r.activityInfo.packageName;name=r.loadLabel(pm).toString();}
    }
    @Override protected void onResume(){
        super.onResume(); int token=++generation;
        ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        memory.setText(String.format(Locale.getDefault(),"%.1f GB available",m.availMem/1073741824.0));
        worker.execute(()->{
            PackageManager pm=getPackageManager();
            List<Entry> sorted=new ArrayList<>();
            for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
                if(!r.activityInfo.packageName.equals(getPackageName()) && r.activityInfo.exported)
                    sorted.add(new Entry(r,pm));
            }
            sorted.sort((a,b)->a.name.compareToIgnoreCase(b.name));
            Map<String,Entry> index=new LinkedHashMap<>();
            for(Entry e:sorted)index.putIfAbsent(e.pkg,e);
            boolean granted=false;
            LinkedHashSet<String> order=new LinkedHashSet<>();
            try{
                AppOpsManager op=getSystemService(AppOpsManager.class);
                if(op.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName())==AppOpsManager.MODE_ALLOWED){
                    long now=System.currentTimeMillis();
                    UsageEvents events=getSystemService(UsageStatsManager.class).queryEvents(now-86400000L,now);
                    UsageEvents.Event event=new UsageEvents.Event();
                    while(events!=null && events.hasNextEvent()){
                        events.getNextEvent(event);
                        if(event.getEventType()==UsageEvents.Event.MOVE_TO_FOREGROUND && index.containsKey(event.getPackageName())){
                            order.remove(event.getPackageName());order.add(event.getPackageName());
                        }
                    }
                    granted=true;
                }
            }catch(RuntimeException e){order.clear();}
            List<String> ids=new ArrayList<>(order);Collections.reverse(ids);
            if(!granted && !android.preference.PreferenceManager.getDefaultSharedPreferences(this).getBoolean("history-hide",false)
                && getDatabasePath("kiss.s3db").isFile()){
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(getDatabasePath("kiss.s3db").getPath(),null,SQLiteDatabase.OPEN_READONLY);
                    Cursor c=db.rawQuery("SELECT record FROM history WHERE record LIKE 'app://%' GROUP BY record ORDER BY MAX(_id) DESC LIMIT 120",null)){
                    while(c.moveToNext()){
                        String[] parts=c.getString(0).substring(6).split("/");
                        if(parts.length==2 && index.containsKey(parts[0]) && !ids.contains(parts[0]))ids.add(parts[0]);
                    }
                }catch(RuntimeException ignored){}
            }
            final boolean system=granted;
            runOnUiThread(()->{if(token!=generation || isFinishing())return;
                loaded=true;usage=system;apps=index;recent=ids;refresh();});
        });
    }
    private void refresh(){
        for(int i=0;i<3;i++){
            TextView t=(TextView)tabs.getChildAt(i);t.setTextColor(i==mode?INK:MINT);t.setBackground(bg(i==mode?MINT:CARD));
        }
        rows.clear();String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        for(String id:mode==RECENT?recent:apps.keySet()){
            Entry e=apps.get(id);
            if(e!=null && (mode!=FOCUS || focus.contains(id)) && (e.name.toLowerCase(Locale.ROOT).contains(q)||id.contains(q)))rows.add(e);
        }
        String hint=mode==FOCUS?"Selected apps only in this list. Use More to edit.":mode==ALL?"Tap an app to open it. More has split and force stop.":usage?"Used in the past 24 hours · not a running task list":"KISS history · Options for system usage access";
        if(rows.isEmpty())hint=!q.isEmpty()?"No matches. Clear your search.":mode==FOCUS?"In All apps, choose More → Add to Focus.":mode==RECENT?"No recent apps. Try All apps or Options → Usage access.":"No launchable apps.";
        if(first!=null)hint=isInMultiWindowMode()?"Choose another app for this pane.":"Split requested. If full screen, use Split screen for help.";
        note.setText(loaded?hint:"Loading apps…");adapter.notifyDataSetChanged();
    }
    private final BaseAdapter adapter=new BaseAdapter(){
        public int getCount(){return rows.size();}
        public Object getItem(int pos){return rows.get(pos);}
        public long getItemId(int pos){return pos;}
        public View getView(int pos,View old,ViewGroup parent){
            Entry e=rows.get(pos);
            LinearLayout row=(LinearLayout)old;
            if(row==null){
                row=new LinearLayout(Overview.this);row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(bg(CARD));
                row.setPadding(dp(12),dp(6),dp(8),dp(6));
                row.addView(new ImageView(Overview.this),dp(38),dp(38));
                TextView name=text("",16,WHITE);name.setMaxLines(2);name.setMinHeight(dp(48));
                row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
                row.addView(button("More",v->{}));
            }
            ((ImageView)row.getChildAt(0)).setImageDrawable(e.info.loadIcon(getPackageManager()));
            ((TextView)row.getChildAt(1)).setText(e.name);
            row.getChildAt(2).setContentDescription("More actions for "+e.name);
            row.getChildAt(2).setOnClickListener(v->actions(e));
            row.setOnClickListener(v->launch(e,false));row.setFocusable(true);
            row.setOnLongClickListener(v->{actions(e);return true;});return row;
        }
    };
    private void msg(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private boolean open(Intent i){
        try{startActivity(i);return true;}catch(RuntimeException e){msg("This action is unavailable on this device.");return false;}
    }
    private void launch(Entry e,boolean split){
        Intent i=Intent.makeMainActivity(new ComponentName(e.pkg,e.info.activityInfo.name));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if(split)i.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        if(split){first=e.pkg;mode=ALL;search.setText("");refresh();}
        if(!open(i)){first=null;refresh();return;}
        if(!split){first=null;finish();}
    }
    private void actions(Entry e){
        String[] labels={"Open","Open beside this menu",focus.contains(e.pkg)?"Remove from Focus":"Add to Focus","App info · Force stop…"};
        new AlertDialog.Builder(this).setTitle(e.name).setItems(labels,(d,n)->{
            if(n<2)launch(e,n==1);
            else if(n==2){
                if(!focus.remove(e.pkg))focus.add(e.pkg);
                prefs.edit().putStringSet("apps",new HashSet<>(focus)).apply();refresh();
            }else new AlertDialog.Builder(this).setTitle("Force stop "+e.name+"?")
                .setMessage("Save your work first. In Android App info, tap Force stop and confirm. Notifications may stop until you reopen the app.")
                .setNegativeButton("Cancel",null).setPositiveButton("App info",(x,y)->open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+e.pkg)))).show();
        }).show();
    }
    private void tasks(){
        if(service!=null && service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS))return;
        new AlertDialog.Builder(this).setTitle("Close tasks")
            .setMessage("Open Samsung Recents with the navigation button or swipe up and hold. Swipe a card away or tap Close all. For Force stop, choose More beside an app.\n\nOptional: KISS Tab can open Recents using its existing accessibility service. It does not read screen content. Keep One UI Home installed for system controls.")
            .setNegativeButton("Back",null).setPositiveButton("Accessibility settings",(d,i)->open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();
    }
    private void splitHelp(){
        new AlertDialog.Builder(this).setTitle("Two apps side by side")
            .setMessage("Choose More → Open beside this menu for the first app. If the menu stays in one pane, tap the second app here.\n\nSamsung controls placement. If the app opens full screen, drag a second app from the Edge panel to the left or right edge. Some apps block split screen.")
            .setPositiveButton("Choose apps",(d,i)->{first=null;mode=ALL;search.setText("");refresh();}).show();
    }
    private void options(){
        new AlertDialog.Builder(this).setTitle("Options").setItems(new String[]{"Usage access · optional","Battery settings","Default home app","About Focus"},(d,i)->{
            if(i==0)new AlertDialog.Builder(this).setTitle("Show recent apps across Android?")
                .setMessage("Usage access lets KISS Tab see which apps you used and when. This list reads the last 24 hours locally. Leave it off for KISS history only. Toggle it off here anytime.")
                .setNegativeButton("Cancel",null).setPositiveButton("Usage access",(a,b)->open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))).show();
            if(i==1)open(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS));
            if(i==2)open(new Intent(Settings.ACTION_HOME_SETTINGS));
            if(i==3)new AlertDialog.Builder(this).setTitle("Focus apps").setMessage("Focus filters this menu only. Android manages RAM and cached processes. On Samsung, search Settings for Background usage limits to manage inactive apps. Restricting an app may delay alerts.")
                .setPositiveButton("OK",null).show();
        }).show();
    }
}
