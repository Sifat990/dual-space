package com.sifat.dualspace;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    LinearLayout root, listBox, cloneBox;
    TextView status;
    EditText search;
    List<ResolveInfo> apps = new ArrayList<>();
    SharedPreferences prefs;
    int dualUserId = -1;
    boolean rootOk = false;

    int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density); }
    GradientDrawable grad(int a,int b,int r){ GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b}); g.setCornerRadius(dp(r)); return g; }
    TextView tv(String s,int size,int color,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
    Button btn(String s,int bg){ Button b=new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setBackground(grad(bg,bg,14)); b.setPadding(dp(14),dp(8),dp(14),dp(8)); return b; }

    protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("dual",MODE_PRIVATE);
        ScrollView sv=new ScrollView(this); sv.setBackgroundColor(0xFF0B0F1E);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(16),dp(18),dp(16),dp(24));
        sv.addView(root); setContentView(sv);

        LinearLayout hero=new LinearLayout(this); hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(grad(0xFF6D28D9,0xFF2563EB,24)); hero.setPadding(dp(20),dp(20),dp(20),dp(20));
        hero.addView(tv("∞  Dual Space-Multi Account",30,Color.WHITE,true));
        hero.addView(tv("Multiple Accounts • Root Clone Engine",14,0xFFE0E7FF,false));
        status=tv("Checking root…",13,0xFFFFF7CC,false); status.setPadding(0,dp(10),0,0); hero.addView(status);
        root.addView(hero);

        LinearLayout row=new LinearLayout(this); row.setPadding(0,dp(14),0,dp(6));
        Button setup=btn("⚡ Setup Clone Space",0xFF7C3AED);
        Button work=btn("Work Profile",0xFF334155);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1); lp.setMargins(0,0,dp(8),0);
        row.addView(setup,lp); row.addView(work,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(row);
        setup.setOnClickListener(v->setupSpace());
        work.setOnClickListener(v->{
            try{ Intent i=new Intent("android.app.action.PROVISION_MANAGED_PROFILE");
                i.putExtra("android.app.extra.PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME",new ComponentName(this,MainActivity.class));
                startActivity(i);
            }catch(Exception e){ toast("Work profile provisioning not available on this ROM"); }
        });

        root.addView(tv("My Clones",20,Color.WHITE,true));
        cloneBox=new LinearLayout(this); cloneBox.setOrientation(LinearLayout.VERTICAL); root.addView(cloneBox);

        TextView h=tv("All Apps — tap to clone",20,Color.WHITE,true); h.setPadding(0,dp(16),0,dp(8)); root.addView(h);
        search=new EditText(this); search.setHint("Search apps…"); search.setHintTextColor(0xFF94A3B8); search.setTextColor(Color.WHITE);
        search.setBackground(grad(0xFF1E293B,0xFF1E293B,14)); search.setPadding(dp(14),dp(10),dp(14),dp(10));
        root.addView(search);
        listBox=new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL); root.addView(listBox);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){ renderApps(s.toString()); }
            public void afterTextChanged(Editable s){}
        });

        loadApps(); renderApps(""); renderClones();
        new Thread(()->{
            String id=sh("id");
            rootOk=id.contains("uid=0");
            dualUserId=findDualUser();
            runOnUiThread(()->status.setText(rootOk?
                ("Root OK • Clone space: "+(dualUserId>=0?("User "+dualUserId+" ready"):"not created yet — tap Setup")):
                "Root not granted — grant KernelSU root to Dual Space"));
        }).start();
    }

    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }

    String sh(String cmd){
        try{
            java.lang.Process p=Runtime.getRuntime().exec(new String[]{"su","-c",cmd});
            BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream()));
            BufferedReader e=new BufferedReader(new InputStreamReader(p.getErrorStream()));
            StringBuilder sb=new StringBuilder(); String l;
            while((l=r.readLine())!=null) sb.append(l).append("\n");
            while((l=e.readLine())!=null) sb.append(l).append("\n");
            p.waitFor(); return sb.toString();
        }catch(Exception ex){ return "ERR "+ex.getMessage(); }
    }

    int findDualUser(){
        String out=sh("pm list users");
        for(String line: out.split("\n")){
            if(line.contains("DualSpace")){
                try{ int a=line.indexOf('{')+1; int c=line.indexOf(':'); return Integer.parseInt(line.substring(a,c).trim()); }catch(Exception ignored){}
            }
        }
        return -1;
    }

    void setupSpace(){
        status.setText("Creating clone space…");
        new Thread(()->{
            if(dualUserId<0){
                String out=sh("pm create-user DualSpace");
                dualUserId=findDualUser();
                if(dualUserId>=0) sh("am start-user "+dualUserId);
                runOnUiThread(()->{ status.setText(dualUserId>=0?("Clone space ready • User "+dualUserId):("Failed: "+out)); toast(dualUserId>=0?"Clone space ready":"Create failed — check root"); });
            } else {
                sh("am start-user "+dualUserId);
                runOnUiThread(()->toast("Clone space already ready (User "+dualUserId+")"));
            }
        }).start();
    }

    void loadApps(){
        Intent i=new Intent(Intent.ACTION_MAIN); i.addCategory(Intent.CATEGORY_LAUNCHER);
        apps=getPackageManager().queryIntentActivities(i,0);
        Collections.sort(apps,(a,b)->a.loadLabel(getPackageManager()).toString().compareToIgnoreCase(b.loadLabel(getPackageManager()).toString()));
    }

    void renderApps(String q){
        listBox.removeAllViews();
        for(ResolveInfo ri: apps){
            String label=ri.loadLabel(getPackageManager()).toString();
            String pkg=ri.activityInfo.packageName;
            if(pkg.equals(getPackageName())) continue;
            if(!q.isEmpty() && !label.toLowerCase().contains(q.toLowerCase())) continue;
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL); card.setBackground(grad(0xFF151D33,0xFF151D33,16));
            card.setPadding(dp(12),dp(10),dp(12),dp(10));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,dp(5),0,dp(5)); card.setLayoutParams(cp);
            ImageView iv=new ImageView(this); iv.setImageDrawable(ri.loadIcon(getPackageManager()));
            card.addView(iv,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout texts=new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL); texts.setPadding(dp(12),0,0,0);
            texts.addView(tv(label,16,Color.WHITE,true));
            texts.addView(tv(pkg,11,0xFF94A3B8,false));
            card.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
            card.addView(tv("＋ Clone",14,0xFFA78BFA,true));
            card.setOnClickListener(v->appDialog(label,pkg,ri.activityInfo.name));
            listBox.addView(card);
        }
    }

    void appDialog(String label,String pkg,String activity){
        new AlertDialog.Builder(this).setTitle(label)
            .setItems(new CharSequence[]{"⚡ Create true clone (root)","▶ Open original","📌 Add clone shortcut"},(d,w)->{
                if(w==0) createClone(label,pkg,activity);
                else if(w==1){ Intent i=getPackageManager().getLaunchIntentForPackage(pkg); if(i!=null)startActivity(i); }
                else addShortcut(label,pkg);
            }).show();
    }

    void createClone(String label,String pkg,String activity){
        toast("Creating new clone of "+label+"…");
        new Thread(()->{
            Set<String> existing=prefs.getStringSet("clones",new HashSet<>());
            int n=1; for(String e:existing) if(e.startsWith(pkg+"|")) n++;
            String uname="DS_"+System.currentTimeMillis()%100000000;
            sh("pm create-user "+uname);
            int uid=-1; String out=sh("pm list users");
            for(String line:out.split("\n")) if(line.contains(uname)){ try{uid=Integer.parseInt(line.substring(line.indexOf('{')+1,line.indexOf(':')).trim());}catch(Exception ignored){} }
            if(uid<0){ runOnUiThread(()->toast("Clone failed — root grant / user limit check")); return; }
            sh("am start-user "+uid);
            String r=sh("cmd package install-existing --user "+uid+" "+pkg);
            if(!r.toLowerCase().contains("installed")) r+=sh("pm install --user "+uid+" -r "+pkg);
            Set<String> set=new HashSet<>(existing);
            set.add(pkg+"|"+label+" Clone "+n+"|"+activity+"|"+uid);
            prefs.edit().putStringSet("clones",set).apply();
            final int fuid=uid; final int fn=n;
            runOnUiThread(()->{ renderClones(); toast(label+" Clone "+fn+" ready — separate data"); launchClone(pkg,activity,fuid); });
        }).start();
    }

    void launchClone(String pkg,String activity,int uid){
        new Thread(()->{
            String out=sh("am start --user "+uid+" -n "+pkg+"/"+activity);
            runOnUiThread(()->toast(out.toLowerCase().contains("error")?("Launch: "+out):"Opening clone…"));
        }).start();
    }

    void addShortcut(String label,String pkg){
        try{
            Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
            android.content.pm.ShortcutManager sm=getSystemService(android.content.pm.ShortcutManager.class);
            if(sm!=null && sm.isRequestPinShortcutSupported()){
                android.content.pm.ShortcutInfo si=new android.content.pm.ShortcutInfo.Builder(this,"clone_"+pkg)
                    .setShortLabel(label+" 2").setLongLabel(label+" Clone")
                    .setIcon(android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.sym_def_app_icon))
                    .setIntent(launch).build();
                sm.requestPinShortcut(si,null); toast("Shortcut requested");
            } else toast("Pin shortcut not supported by launcher");
        }catch(Exception e){ toast("Shortcut failed"); }
    }

    void renderClones(){
        cloneBox.removeAllViews();
        Set<String> set=prefs.getStringSet("clones",new HashSet<>());
        if(set.isEmpty()){ cloneBox.addView(tv("No clones yet. Tap any app below.",13,0xFF94A3B8,false)); return; }
        for(String s: new TreeSet<>(set)){
            String[] p=s.split("\\|"); if(p.length<3) continue; int cuid=p.length>3?Integer.parseInt(p[3]):dualUserId;
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(grad(0xFF2E1065,0xFF1E3A8A,16)); card.setPadding(dp(14),dp(12),dp(14),dp(12));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,dp(5),0,dp(5)); card.setLayoutParams(cp);
            LinearLayout texts=new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(tv(p[1]+" ②",16,Color.WHITE,true));
            texts.addView(tv("Separate account • separate data",11,0xFFC4B5FD,false));
            card.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
            Button open=btn("Open",0xFF7C3AED); Button del=btn("Delete",0xFF991B1B);
            card.addView(open); card.addView(del);
            open.setOnClickListener(v->launchClone(p[0],p[2],cuid));
            del.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Delete clone?")
                .setMessage(p[1]+" clone data (User "+cuid+") will be removed. Your main app/data will NOT be touched.")
                .setPositiveButton("Delete",(d,w)->new Thread(()->{
                    sh("pm uninstall --user "+cuid+" "+p[0]); sh("pm remove-user "+cuid);
                    Set<String> ns=new HashSet<>(prefs.getStringSet("clones",new HashSet<>())); ns.remove(s);
                    prefs.edit().putStringSet("clones",ns).apply();
                    runOnUiThread(()->{ renderClones(); toast("Clone deleted"); });
                }).start())
                .setNegativeButton("Cancel",null).show());
            cloneBox.addView(card);
        }
    }
}
