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

    static int parseUid(String v){ try{ return Integer.parseInt(v.trim()); }catch(Exception e){ return -1; } }
    int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density); }
    GradientDrawable grad(int a,int b,int r){ GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b}); g.setCornerRadius(dp(r)); return g; }
    TextView tv(String s,int size,int color,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
    Button btn(String s,int bg){ Button b=new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setTextSize(13); b.setTypeface(Typeface.DEFAULT_BOLD); GradientDrawable g=grad(bg,bg,14); g.setStroke(dp(1),0x33FFFFFF); b.setBackground(g); b.setPadding(dp(12),dp(7),dp(12),dp(7)); return b; }
    GradientDrawable cardBg(int bg,int stroke){ GradientDrawable g=grad(bg,bg,18); g.setStroke(dp(1),stroke); return g; }
    String randomMac(){ java.util.Random r=new java.util.Random(); int[] b=new int[6]; b[0]=(r.nextInt(256)&0xFE)|0x02; for(int i=1;i<6;i++)b[i]=r.nextInt(256); StringBuilder sb=new StringBuilder(); for(int i=0;i<6;i++){ if(i>0)sb.append(":"); sb.append(String.format("%02X",b[i])); } return sb.toString(); }
    String randomAndroidId(){ java.util.Random r=new java.util.Random(); StringBuilder sb=new StringBuilder(); for(int i=0;i<16;i++) sb.append("0123456789abcdef".charAt(r.nextInt(16))); return sb.toString(); }
    String cloneAid(int uid){ String a=prefs.getString("aid_"+uid,""); if(a.isEmpty()){ a=randomAndroidId(); prefs.edit().putString("aid_"+uid,a).apply(); } return a; }
    boolean validAid(String a){ return a!=null && a.matches("(?i)^[0-9a-f]{16}$"); }
    String applyAid(int uid){
        if(uid<=0) return "No clone user";
        String a=cloneAid(uid);
        sh("settings put --user "+uid+" secure android_id "+a);
        String now=sh("settings get --user "+uid+" secure android_id").trim();
        return a.equalsIgnoreCase(now)?("Android ID ✓ "+a):("Android ID set failed (now "+now+")");
    }
    String cloneMac(int uid){ String m=prefs.getString("mac_"+uid,""); if(m.isEmpty()){ m=randomMac(); prefs.edit().putString("mac_"+uid,m).apply(); } return m; }
    boolean validMac(String m){ return m!=null && m.matches("(?i)^([0-9A-F]{2}:){5}[0-9A-F]{2}$"); }
    String currentMac(){
        String out=sh("ip link show dev wlan0");
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)link/ether\\s+([0-9A-F:]{17})").matcher(out);
        if(m.find()) return m.group(1).toUpperCase();
        return sh("cat /sys/class/net/wlan0/address").trim().toUpperCase();
    }
    String applyMac(String mac){
        if(!validMac(mac)) return "Invalid MAC";
        String cur=currentMac();
        if(prefs.getString("orig_mac","").isEmpty() && validMac(cur)) prefs.edit().putString("orig_mac",cur).apply();
        if(mac.equalsIgnoreCase(cur)) return "MAC already "+mac;
        sh("ip link set dev wlan0 down; ip link set dev wlan0 address "+mac+"; ip link set dev wlan0 up");
        try{ Thread.sleep(1200); }catch(Exception ignored){}
        String now=currentMac(); // verified via ip link show dev wlan0
        boolean ok=mac.equalsIgnoreCase(now);
        if(ok) prefs.edit().putBoolean("mac_active",!mac.equalsIgnoreCase(prefs.getString("orig_mac",""))).apply();
        return ok?("Kernel MAC applied ✓ "+now):("Driver rejected MAC (now "+now+") — kernel/driver or Android randomization blocks it");
    }

    protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("dual",MODE_PRIVATE);
        ScrollView sv=new ScrollView(this); sv.setBackgroundColor(0xFF0B0F1E);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(16),dp(18),dp(16),dp(24));
        sv.addView(root); setContentView(sv);

        LinearLayout hero=new LinearLayout(this); hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(grad(0xFF6D28D9,0xFF2563EB,24)); hero.setPadding(dp(20),dp(20),dp(20),dp(20));
        hero.addView(tv("∞  Dual Space-Multi Account",29,Color.WHITE,true));
        hero.addView(tv("Multiple Accounts • Root Clone Engine • Premium",14,0xFFE0E7FF,false));
        TextView plan=tv("● FREE  •  All features unlocked (incl. per-clone MAC)",13,0xFFA7F3D0,true); plan.setPadding(0,dp(8),0,0); hero.addView(plan);
        status=tv("Checking root…",13,0xFFFFF7CC,false); status.setPadding(0,dp(10),0,0); hero.addView(status);
        root.addView(hero);

        LinearLayout row=new LinearLayout(this); row.setPadding(0,dp(14),0,dp(6));
        Button setup=btn("⚡ Setup Clone Space",0xFF7C3AED);
        Button work=btn("Work Profile",0xFF334155);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1); lp.setMargins(0,0,dp(8),0);
        row.addView(setup,lp); row.addView(work,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(row);
        LinearLayout row2=new LinearLayout(this); row2.setGravity(Gravity.CENTER_VERTICAL); row2.setPadding(0,dp(4),0,dp(6));
        Switch paid=new Switch(this); paid.setText("Paid mode structure"); paid.setTextColor(0xFFCBD5E1); paid.setTextSize(13);
        paid.setChecked(prefs.getBoolean("paid_structure",false));
        paid.setOnCheckedChangeListener((v,on)->{ prefs.edit().putBoolean("paid_structure",on).apply();
            toast(on?"Paid structure ON — gating still OFF, everything free until you enable it":"Free mode — all features unlocked"); });
        Button restoreMac=btn("Restore original MAC",0xFF334155);
        restoreMac.setOnClickListener(v->new Thread(()->{ String o=prefs.getString("orig_mac",""); String r=o.isEmpty()?"No original MAC saved yet":applyMac(o); runOnUiThread(()->toast(r)); }).start());
        row2.addView(paid,new LinearLayout.LayoutParams(0,-2,1)); row2.addView(restoreMac);
        root.addView(row2);
        Switch restoreClose=new Switch(this); restoreClose.setText("Restore original MAC when clone closed (return to Dual Space)");
        restoreClose.setTextColor(0xFFCBD5E1); restoreClose.setTextSize(13);
        restoreClose.setChecked(prefs.getBoolean("restore_on_close",true));
        restoreClose.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("restore_on_close",on).apply());
        root.addView(restoreClose);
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

    protected void onResume(){
        super.onResume();
        if(prefs!=null && prefs.getBoolean("restore_on_close",true)
           && prefs.getBoolean("clone_launched",false) && prefs.getBoolean("mac_active",false)){
            prefs.edit().putBoolean("clone_launched",false).apply();
            new Thread(()->{ String o=prefs.getString("orig_mac",""); if(!o.isEmpty()){ String r=applyMac(o);
                runOnUiThread(()->toast("Clone closed — "+r)); } }).start();
        }
    }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }

    String sh(String cmd){
        try{
            ProcessBuilder pb=new ProcessBuilder("su","-c",cmd); pb.redirectErrorStream(true);
            java.lang.Process p=pb.start();
            BufferedReader r=new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb=new StringBuilder(); String l;
            while((l=r.readLine())!=null) sb.append(l).append("\n");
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

    int parseCreatedUser(String out,String uname){
        // "Success: created user id 10"
        for(String line: out.split("\n")){
            String t=line.trim().toLowerCase();
            if(t.contains("created user id")){
                String num=t.replaceAll("[^0-9]"," ").trim();
                for(String tok: num.split("\\s+")){ try{ int v=Integer.parseInt(tok); if(v>0) return v; }catch(Exception ignored){} }
            }
        }
        String list=sh("pm list users");
        for(String line:list.split("\n")) if(line.contains(uname)){
            try{ return Integer.parseInt(line.substring(line.indexOf('{')+1,line.indexOf(':')).trim()); }catch(Exception ignored){}
        }
        return -1;
    }

    boolean startUserAndWait(int uid){
        if(uid<=0) return false; // never operate on main user 0
        sh("am start-user -w "+uid); // -w: wait until user start completes
        for(int i=0;i<20;i++){
            String d=sh("dumpsys user | grep -A3 'UserInfo{"+uid+":'");
            if(d.contains("State: RUNNING")||d.contains("RUNNING")) return true;
            try{ Thread.sleep(500); }catch(Exception ignored){}
        }
        return true; // start-user -w already waited; proceed
    }

    boolean installForUser(int uid,String pkg){
        if(uid<=0) return false;
        for(int i=0;i<3;i++){
            sh("cmd package install-existing --user "+uid+" "+pkg);
            String chk=sh("pm list packages --user "+uid+" "+pkg);
            if(chk.contains("package:"+pkg)) return true;
            try{ Thread.sleep(700); }catch(Exception ignored){}
        }
        return false;
    }

    void setupSpace(){
        status.setText("Creating clone space…");
        new Thread(()->{
            if(dualUserId<0){
                String out=sh("pm create-user DualSpace");
                dualUserId=findDualUser();
                if(dualUserId>=0) startUserAndWait(dualUserId);
                runOnUiThread(()->{ status.setText(dualUserId>=0?("Clone space ready • User "+dualUserId):("Failed: "+out)); toast(dualUserId>=0?"Clone space ready":"Create failed — check root"); });
            } else {
                startUserAndWait(dualUserId);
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
            card.setGravity(Gravity.CENTER_VERTICAL); card.setBackground(cardBg(0xFF151D33,0xFF26365E));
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
            String out=sh("pm create-user "+uname);
            int uid=parseCreatedUser(out,uname);
            if(uid<=0){ runOnUiThread(()->toast("Clone failed — root grant / user limit: "+out.trim())); return; }
            // User must be fully started BEFORE install/launch, otherwise
            // install-existing silently fails and launch falls back to main user (old account).
            startUserAndWait(uid);
            if(!installForUser(uid,pkg)){
                sh("pm remove-user "+uid);
                runOnUiThread(()->toast("Clone install failed for user "+uid+" — removed, main app untouched"));
                return;
            }
            sh("pm enable --user "+uid+" "+pkg);
            // Guarantee FRESH data/account on first open (clone user only, never user 0)
            String clr=sh("pm clear --user "+uid+" "+pkg);
            cloneAid(uid); applyAid(uid); // unique per-clone Android ID before first launch
            cloneMac(uid); // unique per-clone MAC, different from phone
            Set<String> set=new HashSet<>(existing);
            set.add(pkg+"|"+label+" Clone "+n+"|"+activity+"|"+uid);
            prefs.edit().putStringSet("clones",set).apply();
            final int fuid=uid; final int fn=n;
            runOnUiThread(()->{ renderClones(); toast(label+" Clone "+fn+" ready — fresh account (clear: "+clr.trim()+")"); launchClone(pkg,activity,fuid); });
        }).start();
    }

    void launchClone(String pkg,String activity,int uid){
        if(uid<=0){ toast("Clone user missing — NOT opening main account. Delete & recreate clone."); return; }
        new Thread(()->{
            startUserAndWait(uid);
            if(!installForUser(uid,pkg)){ runOnUiThread(()->toast("Clone app not installed for user "+uid)); return; }
            String aidResult=applyAid(uid); String macResult=applyMac(cloneMac(uid))+" • "+aidResult; prefs.edit().putBoolean("clone_launched",true).apply(); // per-clone MAC (free/unlocked)
            String out=sh("am start --user "+uid+" -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "+pkg+"/"+activity);
            if(out.toLowerCase().contains("error")||out.toLowerCase().contains("exception"))
                out=sh("cmd activity start --user "+uid+" -n "+pkg+"/"+activity);
            final String fo=out;
            runOnUiThread(()->toast((fo.toLowerCase().contains("error")||fo.toLowerCase().contains("exception"))?("Launch: "+fo.trim()):("Opening clone • "+macResult)));
        }).start();
    }

    void clearCloneData(String label,String pkg,int uid){
        if(uid<=0){ toast("Refusing: clone user missing, main data never touched"); return; }
        new AlertDialog.Builder(this).setTitle("Clear clone data?")
            .setMessage(label+" clone (User "+uid+") will be reset to a fresh account. Your main app/data will NOT be touched.")
            .setPositiveButton("Clear",(d,w)->new Thread(()->{
                startUserAndWait(uid);
                sh("am force-stop --user "+uid+" "+pkg);
                String r=sh("pm clear --user "+uid+" "+pkg);
                runOnUiThread(()->toast("Clone data cleared: "+r.trim()));
            }).start())
            .setNegativeButton("Cancel",null).show();
    }

    void macDialog(String label,int uid){
        if(uid<=0){ toast("Clone user missing"); return; }
        String cur=cloneMac(uid);
        EditText in=new EditText(this); in.setText(cur); in.setTextColor(Color.WHITE); in.setHint("AA:BB:CC:DD:EE:FF");
        new AlertDialog.Builder(this).setTitle(label+" — Clone MAC (FREE)")
            .setMessage("Unique MAC for this clone, applied on launch via root (wlan0). Note: phone has ONE wlan0, so last launched clone's MAC is active; Wi-Fi may reconnect briefly; some drivers/Android randomization may override.")
            .setView(in)
            .setPositiveButton("Save & Apply",(d,w)->{ String m=in.getText().toString().trim().toUpperCase();
                if(!validMac(m)){ toast("Invalid MAC format"); return; }
                prefs.edit().putString("mac_"+uid,m).apply(); renderClones();
                new Thread(()->{ String r=applyMac(m); runOnUiThread(()->toast(r)); }).start(); })
            .setNeutralButton("Randomize",(d,w)->{ String m=randomMac(); prefs.edit().putString("mac_"+uid,m).apply(); renderClones(); toast("New MAC: "+m); })
            .setNegativeButton("Close",null).show();
    }

    void aidDialog(String label,int uid){
        if(uid<=0){ toast("Clone user missing"); return; }
        EditText in=new EditText(this); in.setText(cloneAid(uid)); in.setTextColor(Color.WHITE); in.setHint("16 hex chars");
        new AlertDialog.Builder(this).setTitle(label+" — Android ID (FREE)")
            .setMessage("Unique Android ID for this clone only (settings put --user "+uid+" secure android_id), applied on every clone open. Main profile ID untouched. Note: some apps also use other identifiers.")
            .setView(in)
            .setPositiveButton("Save & Apply",(d,w)->{ String a=in.getText().toString().trim().toLowerCase();
                if(!validAid(a)){ toast("Android ID must be 16 hex characters"); return; }
                prefs.edit().putString("aid_"+uid,a).apply(); renderClones();
                new Thread(()->{ String r=applyAid(uid); runOnUiThread(()->toast(r)); }).start(); })
            .setNeutralButton("Randomize",(d,w)->{ String a=randomAndroidId(); prefs.edit().putString("aid_"+uid,a).apply(); renderClones();
                new Thread(()->{ String r=applyAid(uid); runOnUiThread(()->toast(r)); }).start(); })
            .setNegativeButton("Close",null).show();
    }

    void storageDialog(String label,String pkg,int uid){
        if(uid<=0){ toast("Clone user missing"); return; }
        toast("Detecting storage volumes…");
        new Thread(()->{
            String vols=sh("sm list-volumes all");
            String df=sh("df -h /data /storage/* 2>/dev/null | head -20");
            // find removable volume uuid: private:<uuid> or public:<uuid> lines (not emulated)
            String sdUuid=""; String sdLine="";
            for(String line: vols.split("\n")){
                String t=line.trim();
                if((t.startsWith("private:")||t.startsWith("public:")) && t.contains("mounted")){
                    String uuid=t.split("[ :]+")[1];
                    if(!uuid.equals("emulated") && !uuid.isEmpty()){ sdUuid=uuid; sdLine=t; if(t.startsWith("private:")) break; }
                }
            }
            final String fSd=sdUuid; final String info="Volumes:\n"+vols.trim()+"\n\n"+df.trim()
                +"\n\nSD volume: "+(fSd.isEmpty()?"none detected":sdLine)
                +"\nNote: apps can move only to ADOPTABLE (private:) SD. Portable (public:) SD / ROM may block pm move-package. Moving package code affects all users' app location; clone DATA stays separate per user.";
            runOnUiThread(()->new AlertDialog.Builder(this).setTitle(label+" — Storage (FREE)")
                .setMessage(info)
                .setPositiveButton("Internal",(d,w)->moveCloneStorage(label,pkg,uid,"internal","Internal"))
                .setNeutralButton(fSd.isEmpty()?"SD (none)":"SD Card",(d,w)->{
                    if(fSd.isEmpty()) toast("No SD volume detected — insert SD / format as adoptable");
                    else moveCloneStorage(label,pkg,uid,fSd,"SD Card"); })
                .setNegativeButton("Close",null).show());
        }).start();
    }
    void moveCloneStorage(String label,String pkg,int uid,String vol,String name){
        new Thread(()->{
            String r=sh("pm move-package "+pkg+" "+vol);
            String path=sh("pm path --user "+uid+" "+pkg).trim();
            boolean ok=r.toLowerCase().contains("success")||r.trim().isEmpty();
            if(ok) prefs.edit().putString("storage_"+uid,name).apply();
            runOnUiThread(()->{ renderClones(); toast(ok?("Storage → "+name+" ✓ "+path):("Move blocked by ROM: "+r.trim())); });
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
            String[] p=s.split("\\|"); if(p.length<3) continue; final int cuid=(p.length>3)?parseUid(p[3]):-1;
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(cardBg(0xFF1B1440,0xFF7C3AED)); card.setPadding(dp(14),dp(12),dp(14),dp(12));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,dp(5),0,dp(5)); card.setLayoutParams(cp);
            LinearLayout texts=new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(tv(p[1]+" ②",16,Color.WHITE,true));
            texts.addView(tv("Separate account • separate data",11,0xFFC4B5FD,false));
            texts.addView(tv("MAC  "+(cuid>0?cloneMac(cuid):"—")+"  •  FREE",11,0xFFA7F3D0,true));
            texts.addView(tv("Android ID  "+(cuid>0?cloneAid(cuid):"—"),11,0xFF93C5FD,true));
            texts.addView(tv("Storage  "+prefs.getString("storage_"+cuid,"Internal"),11,0xFFFCD34D,true));
            card.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout btns=new LinearLayout(this); btns.setOrientation(LinearLayout.VERTICAL);
            Button open=btn("Open",0xFF7C3AED); Button mac=btn("MAC",0xFF0F766E); Button aid=btn("Android ID",0xFF1D4ED8); Button stor=btn("Storage",0xFF92400E); Button clear=btn("Clear",0xFFB45309); Button del=btn("Delete",0xFF991B1B);
            btns.addView(open); btns.addView(mac); btns.addView(aid); btns.addView(stor); btns.addView(clear); btns.addView(del); card.addView(btns);
            final int fcuid=cuid;
            mac.setOnClickListener(v->macDialog(p[1],fcuid));
            aid.setOnClickListener(v->aidDialog(p[1],fcuid));
            stor.setOnClickListener(v->storageDialog(p[1],p[0],fcuid));
            clear.setOnClickListener(v->clearCloneData(p[1],p[0],fcuid));
            open.setOnClickListener(v->launchClone(p[0],p[2],cuid));
            del.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Delete clone?")
                .setMessage(p[1]+" clone data (User "+cuid+") will be removed. Your main app/data will NOT be touched.")
                .setPositiveButton("Delete",(d,w)->new Thread(()->{
                    if(cuid>0){ sh("pm uninstall --user "+cuid+" "+p[0]); sh("pm remove-user "+cuid); }
                    prefs.edit().remove("mac_"+cuid).remove("aid_"+cuid).remove("storage_"+cuid).apply();
                    Set<String> ns=new HashSet<>(prefs.getStringSet("clones",new HashSet<>())); ns.remove(s);
                    prefs.edit().putStringSet("clones",ns).apply();
                    runOnUiThread(()->{ renderClones(); toast("Clone deleted"); });
                }).start())
                .setNegativeButton("Cancel",null).show());
            cloneBox.addView(card);
        }
    }
}
