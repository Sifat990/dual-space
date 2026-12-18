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
    String wifiIface(){
        String c=prefs.getString("wifi_iface","");
        if(!c.isEmpty()) return c;
        String ls=sh("ls /sys/class/net");
        for(String n: ls.split("\\s+")){ n=n.trim();
            if(n.startsWith("wlan")||n.startsWith("wl")){ prefs.edit().putString("wifi_iface",n).apply(); log("wifi iface="+n); return n; } }
        return "wlan0";
    }
    java.util.List<String> wifiIfaces(){
        java.util.List<String> r=new java.util.ArrayList<>(); r.add(wifiIface());
        String ls=sh("ls /sys/class/net");
        for(String n: ls.split("\\s+")){ n=n.trim();
            if((n.startsWith("wlan")||n.startsWith("wl"))&&!r.contains(n)) r.add(n); }
        return r;
    }
    String currentMac(String iface){
        String out=sh("ip link show dev "+iface);
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)link/ether\\s+([0-9A-F:]{17})").matcher(out);
        if(m.find()) return m.group(1).toUpperCase();
        return sh("cat /sys/class/net/"+iface+"/address").trim().toUpperCase();
    }
    String currentMac(){ return currentMac(wifiIface()); }
    boolean waitMac(String iface,String mac,int tries){
        for(int i=0;i<tries;i++){ if(mac.equalsIgnoreCase(currentMac(iface))) return true;
            try{ Thread.sleep(500); }catch(Exception ignored){} }
        return mac.equalsIgnoreCase(currentMac(iface));
    }
    String applyMac(String mac){
        if(!validMac(mac)) return "Invalid MAC";
        mac=mac.toUpperCase();
        String iface=wifiIface();
        String cur=currentMac(iface);
        log("applyMac target="+mac+" iface="+iface+" cur="+cur);
        if(prefs.getString("orig_mac","").isEmpty() && validMac(cur) && !cur.equals(mac))
            prefs.edit().putString("orig_mac",cur).apply();
        if(mac.equalsIgnoreCase(cur)){ prefs.edit().putBoolean("mac_active",!mac.equalsIgnoreCase(prefs.getString("orig_mac",""))).apply(); return "Kernel MAC already "+mac; }
        // 0) Kill Android MAC randomization so framework does not overwrite kernel MAC
        shL("rand-off","settings put global wifi_mac_randomization_enabled 0; "
            +"settings put global wifi_connected_mac_randomization_enabled 0; "
            +"settings put global wifi_p2p_mac_randomization_enabled 0; "
            +"settings put global wifi_scan_mac_randomization_enabled 0");
        for(String ifc: wifiIfaces()){
            // A) svc wifi disable -> kernel ip link down/address/up -> verify -> svc wifi enable -> verify again
            shL("A-svc-off","svc wifi disable; cmd wifi set-wifi-enabled disabled");
            try{ Thread.sleep(1500); }catch(Exception ignored){}
            shL("A-ip","ip link set dev "+ifc+" down; ip link set dev "+ifc+" address "+mac+"; ip link set dev "+ifc+" up");
            boolean pre=waitMac(ifc,mac,4); log("A pre-enable verify="+pre+" now="+currentMac(ifc));
            shL("A-svc-on","svc wifi enable; cmd wifi set-wifi-enabled enabled");
            try{ Thread.sleep(2000); }catch(Exception ignored){}
            if(waitMac(ifc,mac,6)){ prefs.edit().putBoolean("mac_active",!mac.equalsIgnoreCase(prefs.getString("orig_mac",""))).apply();
                log("MAC OK via A "+ifc); return "Kernel MAC applied \u2713 "+mac+" ("+ifc+")"; }
            log("A failed after enable now="+currentMac(ifc)+" pre="+pre);
            // B) framework up: quick down/address/up (re-apply after enable reset)
            shL("B-ip","ip link set dev "+ifc+" down; ip link set dev "+ifc+" address "+mac+"; ip link set dev "+ifc+" up");
            if(waitMac(ifc,mac,6)){ prefs.edit().putBoolean("mac_active",!mac.equalsIgnoreCase(prefs.getString("orig_mac",""))).apply();
                log("MAC OK via B "+ifc); return "Kernel MAC applied \u2713 "+mac+" ("+ifc+")"; }
            // C) busybox / toybox ifconfig hw ether
            shL("C-ifconfig","svc wifi disable; sleep 1; ifconfig "+ifc+" down; ifconfig "+ifc+" hw ether "+mac+"; ifconfig "+ifc+" up; svc wifi enable");
            try{ Thread.sleep(2000); }catch(Exception ignored){}
            if(waitMac(ifc,mac,6)){ prefs.edit().putBoolean("mac_active",!mac.equalsIgnoreCase(prefs.getString("orig_mac",""))).apply();
                log("MAC OK via C "+ifc); return "Kernel MAC applied \u2713 "+mac+" ("+ifc+")"; }
            // D) address-only + sysfs attempt
            shL("D-addr","ip link set dev "+ifc+" address "+mac+"; echo "+mac+" > /sys/class/net/"+ifc+"/address");
            if(waitMac(ifc,mac,4)){ prefs.edit().putBoolean("mac_active",!mac.equalsIgnoreCase(prefs.getString("orig_mac",""))).apply();
                log("MAC OK via D "+ifc); return "Kernel MAC applied \u2713 "+mac+" ("+ifc+")"; }
            log("all MAC attempts failed on "+ifc+" now="+currentMac(ifc));
        }
        String now=currentMac(iface);
        return "MAC not applied (now "+now+") \u2014 see Diagnostic Log";
    }


    // v1.8: background root MAC watcher. Diagnostic log showed kernel MAC applies
    // pre-enable (verify=true) but framework overwrites it with a randomized MAC on
    // Wi-Fi enable/reconnect. Watcher polls wlan0 and re-applies target whenever it
    // changes, until stable 30s (max 15 reapplies, then gives up and logs).
    void stopMacWatcher(){ sh("kill $(cat /data/local/tmp/ds_mac_watcher.pid 2>/dev/null) 2>/dev/null; pkill -f ds_mac_watcher.sh 2>/dev/null; echo stopped"); }
    void startMacWatcher(String mac,int uid){
        if(!validMac(mac)) return;
        mac=mac.toUpperCase();
        String iface=wifiIface();
        String cur=currentMac(iface);
        if(prefs.getString("orig_mac","").isEmpty() && validMac(cur) && !cur.equals(mac))
            prefs.edit().putString("orig_mac",cur).apply();
        prefs.edit().putBoolean("mac_active",!mac.equalsIgnoreCase(prefs.getString("orig_mac",""))).apply();
        String script="#!/system/bin/sh\n"
          +"TARGET=$1; IFACE=$2; UIDN=$3\n"
          +"echo \"watcher start target=$TARGET iface=$IFACE uid=$UIDN $(date)\"\n"
          +"for k in wifi_mac_randomization_enabled wifi_connected_mac_randomization_enabled wifi_p2p_mac_randomization_enabled wifi_scan_mac_randomization_enabled; do settings put global $k 0; settings put --user $UIDN global $k 0 2>/dev/null; done\n"
          +"cmd wifi set-mac-randomization disabled 2>&1\n"
          +"cmd wifi set-mac-randomization-enabled 0 2>&1\n"
          +"cmd wifi help 2>&1 | grep -i mac\n"
          +"stable=0; tries=0; end=$(( $(date +%s) + 600 ))\n"
          +"while [ $(date +%s) -lt $end ]; do\n"
          +" cur=$(cat /sys/class/net/$IFACE/address 2>/dev/null | tr a-f A-F)\n"
          +" if [ \"$cur\" = \"$TARGET\" ]; then stable=$((stable+2)); echo \"ok cur=$cur stable=${stable}s\"; [ $stable -ge 30 ] && { echo \"MAC STABLE $TARGET done\"; exit 0; }\n"
          +" else stable=0; tries=$((tries+1)); echo \"reapply $tries cur=$cur target=$TARGET\"; [ $tries -gt 15 ] && { echo \"GIVE UP after 15 reapplies cur=$cur\"; exit 1; }\n"
          +"  ip link set dev $IFACE down; ip link set dev $IFACE address $TARGET; ip link set dev $IFACE up; sleep 6; fi\n"
          +" sleep 2\n"
          +"done\n"
          +"echo \"watcher timeout cur=$(cat /sys/class/net/$IFACE/address)\"\n";
        try{
            String b64=android.util.Base64.encodeToString(script.getBytes("UTF-8"),android.util.Base64.NO_WRAP);
            stopMacWatcher();
            String out=sh("echo "+b64+" | base64 -d > /data/local/tmp/ds_mac_watcher.sh; chmod 755 /data/local/tmp/ds_mac_watcher.sh; "
                +"nohup sh /data/local/tmp/ds_mac_watcher.sh "+mac+" "+iface+" "+uid+" > /data/local/tmp/ds_mac.log 2>&1 & echo $! > /data/local/tmp/ds_mac_watcher.pid; cat /data/local/tmp/ds_mac_watcher.pid");
            log("mac-watcher started target="+mac+" iface="+iface+" pid="+out.trim());
        }catch(Exception e){ log("mac-watcher start failed "+e); }
    }
    void importWatcherLog(){
        String tail=sh("tail -30 /data/local/tmp/ds_mac.log 2>/dev/null");
        if(tail!=null && !tail.trim().isEmpty()) log("mac-watcher log:\n"+tail.trim());
    }


    // ===== v2.0 UI like Multiple Accounts reference =====
    void showHome(){
        ScrollView sv=new ScrollView(this); sv.setBackgroundColor(0xFFF2F5FA);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        sv.addView(root); setContentView(sv);
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(grad(0xFF2196F3,0xFF1565C0,0)); header.setPadding(dp(20),dp(22),dp(20),dp(18));
        header.addView(tv("Multiple Accounts",27,Color.WHITE,true));
        header.addView(tv("Dual Space-Multi Account  •  v2.0  •  FREE",13,0xFFD6E9FF,false));
        status=tv("Checking root…",12,0xFFFFF3C4,false); status.setPadding(0,dp(8),0,0); header.addView(status);
        LinearLayout hrow=new LinearLayout(this); hrow.setPadding(0,dp(12),0,0);
        Button upd=btn("⬆ Update",0xFF0D47A1); upd.setOnClickListener(v->checkUpdate(true));
        Button diag=btn("Diagnostic",0xFF0D47A1); diag.setOnClickListener(v->showLog());
        Button setup=btn("⚡ Setup",0xFF0D47A1); setup.setOnClickListener(v->setupSpace());
        hrow.addView(upd); hrow.addView(diag); hrow.addView(setup); header.addView(hrow);
        root.addView(header);
        LinearLayout body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(16),dp(14),dp(16),dp(28));
        root.addView(body);
        // notification hint
        TextView hint=tv("🔔  Enable notifications so clone messages & updates reach you on time.  Tap to open settings ›",13,0xFF37474F,false);
        hint.setBackground(cardBg(0xFFFFF8E1,0xFFFFE082)); hint.setPadding(dp(14),dp(12),dp(14),dp(12));
        hint.setOnClickListener(v->{ try{ startActivity(new Intent("android.settings.APP_NOTIFICATION_SETTINGS").putExtra("android.provider.extra.APP_PACKAGE",getPackageName())); }catch(Exception e){ toast("Open Settings → Apps → Dual Space → Notifications"); } });
        body.addView(hint);
        TextView h=tv("My Clones",19,0xFF263238,true); h.setPadding(0,dp(16),0,dp(8)); body.addView(h);
        cloneBox=new LinearLayout(this); cloneBox.setOrientation(LinearLayout.VERTICAL); body.addView(cloneBox);
        Switch restoreClose=new Switch(this); restoreClose.setText("Restore original MAC when clone closed");
        restoreClose.setTextColor(0xFF455A64); restoreClose.setTextSize(13);
        restoreClose.setChecked(prefs.getBoolean("restore_on_close",true));
        restoreClose.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("restore_on_close",on).apply());
        body.addView(restoreClose);
        Button restoreMac=btn("Restore original MAC",0xFF546E7A);
        restoreMac.setOnClickListener(v->new Thread(()->{ stopMacWatcher(); importWatcherLog(); String o=prefs.getString("orig_mac",""); String r=o.isEmpty()?"No original MAC saved yet":applyMac(o); runOnUiThread(()->toast(r)); }).start());
        body.addView(restoreMac);
        renderClones();
        new Thread(()->{ String id=sh("id"); rootOk=id.contains("uid=0"); dualUserId=findDualUser();
            runOnUiThread(()->{ if(status!=null) status.setText(rootOk?("Root OK • Clone space: "+(dualUserId>=0?"ready":"tap Setup")):"Root not granted — grant KernelSU root"); }); }).start();
    }
    void showAddApps(){
        LinearLayout page=new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setBackgroundColor(0xFFF2F5FA);
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.HORIZONTAL); header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(grad(0xFF2196F3,0xFF1565C0,0)); header.setPadding(dp(14),dp(18),dp(14),dp(16));
        TextView back=tv("‹",30,Color.WHITE,true); back.setPadding(dp(6),0,dp(14),0); back.setOnClickListener(v->showHome());
        header.addView(back); header.addView(tv("Add App",22,Color.WHITE,true));
        page.addView(header);
        search=new EditText(this); search.setHint("Search apps…"); search.setHintTextColor(0xFF90A4AE); search.setTextColor(0xFF263238);
        search.setBackground(cardBg(Color.WHITE,0xFFCFD8DC)); search.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2); sp.setMargins(dp(16),dp(14),dp(16),dp(6)); search.setLayoutParams(sp);
        page.addView(search);
        ScrollView sv=new ScrollView(this); listBox=new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setPadding(dp(16),dp(6),dp(16),dp(24)); sv.addView(listBox); page.addView(sv);
        setContentView(page);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){ renderApps(s.toString()); }
            public void afterTextChanged(Editable s){}
        });
        renderApps("");
    }
    void secretZone(){
        String pin=prefs.getString("secret_pin","");
        EditText in=new EditText(this); in.setInputType(0x00000012); in.setHint(pin.isEmpty()?"Set 4-digit PIN":"Enter PIN"); in.setTextColor(0xFF263238);
        new AlertDialog.Builder(this).setTitle("🔒 Secret Zone").setView(in)
          .setPositiveButton(pin.isEmpty()?"Set PIN":"Open",(d,w)->{
            String v=in.getText().toString().trim();
            if(pin.isEmpty()){ if(v.length()<4){toast("PIN must be 4+ digits");return;} prefs.edit().putString("secret_pin",v).apply(); toast("Secret Zone PIN set ✓ Long-press a clone → Secret Zone to hide it here"); }
            else if(!v.equals(pin)) toast("Wrong PIN");
            else { Set<String> sec=prefs.getStringSet("secret_uids",new HashSet<>());
              new AlertDialog.Builder(this).setTitle("🔒 Secret Zone")
                .setMessage(sec.isEmpty()?"No secret clones yet. Long-press a clone, then Secret Zone.":"Secret clones: "+sec.size()+" hidden from main grid. Tap Unhide all to show them again.")
                .setPositiveButton("Unhide all",(d2,w2)->{ prefs.edit().remove("secret_uids").apply(); renderClones(); toast("All clones visible"); })
                .setNegativeButton("Close",null).show(); }
          }).setNegativeButton("Cancel",null).show();
    }
    void vipDialog(){
        new AlertDialog.Builder(this).setTitle("👑 Get VIP")
          .setMessage("VIP is FREE right now - every feature unlocked: unlimited clones, per-clone MAC, Android ID, storage choice, Secret Zone, shortcuts. Paid VIP later only when Sifat enables it.")
          .setPositiveButton("Enjoy FREE ✓",null).show();
    }
    void oneKeyRepair(String label,String pkg,String activity,int uid){
        if(uid<=0){ toast("Clone user missing"); return; }
        toast("One Key Repair: "+label+"…");
        new Thread(()->{ startUserAndWait(uid); boolean ok=installForUser(uid,pkg);
            addingStep("Preparing fresh account…"); sh("pm enable --user "+uid+" "+pkg); applyAid(uid); startMacWatcher(cloneMac(uid),uid);
            runOnUiThread(()->{ pinCloneShortcut(label,pkg,activity,uid); toast(ok?"Repair done ✓ clone ready":"Repair: install check failed — see Diagnostic Log"); }); }).start();
    }
    void editCloneName(String entry,String pkg,String oldLabel,String activity,int uid){
        EditText in=new EditText(this); in.setText(oldLabel); in.setTextColor(0xFF263238);
        new AlertDialog.Builder(this).setTitle("Edit name").setView(in)
          .setPositiveButton("Save",(d,w)->{ String nl=in.getText().toString().trim(); if(nl.isEmpty())return;
            Set<String> ns=new HashSet<>(prefs.getStringSet("clones",new HashSet<>())); ns.remove(entry);
            ns.add(pkg+"|"+nl+"|"+activity+"|"+uid); prefs.edit().putStringSet("clones",ns).apply(); renderClones(); toast("Renamed: "+nl); })
          .setNegativeButton("Cancel",null).show();
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("dual",MODE_PRIVATE);
        loadApps(); showHome();
        handleShortcut(getIntent());
        if(getIntent()==null||getIntent().getStringExtra("clone_pkg")==null) checkUpdate(false);
    }

    protected void onNewIntent(Intent i){ super.onNewIntent(i); setIntent(i); handleShortcut(i); }
    void handleShortcut(Intent i){
        if(i==null) return;
        String pkg=i.getStringExtra("clone_pkg"); String act=i.getStringExtra("clone_act");
        int uid=i.getIntExtra("clone_uid",-1);
        if(pkg!=null && act!=null && uid>0){ toast("Opening "+i.getStringExtra("clone_label")+"…"); launchClone(pkg,act,uid); }
    }
    protected void onResume(){
        super.onResume();
        if(prefs!=null && prefs.getBoolean("restore_on_close",true)
           && prefs.getBoolean("clone_launched",false) && prefs.getBoolean("mac_active",false)){
            prefs.edit().putBoolean("clone_launched",false).apply();
            new Thread(()->{ stopMacWatcher(); importWatcherLog(); String o=prefs.getString("orig_mac",""); if(!o.isEmpty()){ String r=applyMac(o);
                runOnUiThread(()->toast("Clone closed — "+r)); } }).start();
        }
    }
    void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }

    void log(String msg){
        try{ String old=prefs.getString("diag_log","");
            String line=new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date())+" "+msg+"\n";
            String all=old+line; if(all.length()>30000) all=all.substring(all.length()-30000);
            prefs.edit().putString("diag_log",all).apply();
        }catch(Exception ignored){}
    }
    String shL(String label,String cmd){ String o=sh(cmd); log(label+" $ "+cmd+" => "+o.trim().replace("\n"," | ")); return o; }
    void showLog(){
        TextView t=tv(prefs.getString("diag_log","(empty)"),11,Color.WHITE,false); t.setPadding(dp(14),dp(10),dp(14),dp(10));
        ScrollView sc=new ScrollView(this); sc.addView(t);
        new AlertDialog.Builder(this).setTitle("Diagnostic Log").setView(sc)
            .setPositiveButton("Close",null)
            .setNeutralButton("Clear",(d,w)->{ prefs.edit().remove("diag_log").apply(); toast("Log cleared"); }).show();
    }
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
            card.setGravity(Gravity.CENTER_VERTICAL); card.setBackground(cardBg(Color.WHITE,0xFFE3EAF2));
            card.setPadding(dp(12),dp(10),dp(12),dp(10));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,dp(5),0,dp(5)); card.setLayoutParams(cp);
            ImageView iv=new ImageView(this); iv.setImageDrawable(ri.loadIcon(getPackageManager()));
            card.addView(iv,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout texts=new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL); texts.setPadding(dp(12),0,0,0);
            texts.addView(tv(label,16,0xFF263238,true));
            texts.addView(tv(pkg,11,0xFF90A4AE,false));
            card.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
            TextView plus=tv("+",22,Color.WHITE,true); plus.setGravity(Gravity.CENTER); plus.setBackground(grad(0xFF2196F3,0xFF1565C0,20)); card.addView(plus,new LinearLayout.LayoutParams(dp(40),dp(40)));
            card.setOnClickListener(v->createClone(label,pkg,ri.activityInfo.name));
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

    ProgressDialog addingDlg; void addingStep(String m){ runOnUiThread(()->{ if(addingDlg!=null) addingDlg.setMessage(m); }); }
    void createClone(String label,String pkg,String activity){
        addingDlg=new ProgressDialog(this); addingDlg.setTitle("Adding "+label);
        addingDlg.setMessage("Creating clone space…"); addingDlg.setCancelable(false); addingDlg.show();
        new Thread(()->{
            Set<String> existing=prefs.getStringSet("clones",new HashSet<>());
            int n=1; for(String e:existing) if(e.startsWith(pkg+"|")) n++;
            String uname="DS_"+System.currentTimeMillis()%100000000;
            String out=sh("pm create-user "+uname);
            int uid=parseCreatedUser(out,uname);
            if(uid<=0){ runOnUiThread(()->{ if(addingDlg!=null)addingDlg.dismiss(); toast("Clone failed — root grant / user limit: "+out.trim()); }); return; }
            // User must be fully started BEFORE install/launch, otherwise
            // install-existing silently fails and launch falls back to main user (old account).
            addingStep("Starting clone…"); startUserAndWait(uid);
            addingStep("Installing "+label+" into clone…");
            if(!installForUser(uid,pkg)){
                sh("pm remove-user "+uid);
                runOnUiThread(()->{ if(addingDlg!=null)addingDlg.dismiss(); toast("Clone install failed for user "+uid+" — removed, main app untouched"); });
                return;
            }
            addingStep("Preparing fresh account…"); sh("pm enable --user "+uid+" "+pkg);
            // Guarantee FRESH data/account on first open (clone user only, never user 0)
            String clr=sh("pm clear --user "+uid+" "+pkg);
            cloneAid(uid); applyAid(uid); // unique per-clone Android ID before first launch
            cloneMac(uid); // unique per-clone MAC, different from phone
            Set<String> set=new HashSet<>(existing);
            set.add(pkg+"|"+label+" Clone "+n+"|"+activity+"|"+uid);
            prefs.edit().putStringSet("clones",set).apply();
            final int fuid=uid; final int fn=n;
            runOnUiThread(()->{ if(addingDlg!=null)addingDlg.dismiss(); showHome(); pinCloneShortcut(label+" Clone "+fn,pkg,activity,fuid); toast(label+" Clone "+fn+" ready — fresh account, shortcut added to home screen"); launchClone(pkg,activity,fuid); });
        }).start();
    }

    void launchClone(String pkg,String activity,int uid){
        if(uid<=0){ toast("Clone user missing \u2014 NOT opening main account. Delete & recreate clone."); return; }
        toast("Opening clone\u2026");
        new Thread(()->{
            // v1.8: OPEN CLONE FIRST. Old order ran ~20s of MAC svc wifi disable/enable
            // before switch-user, so clone appeared to not open at all.
            log("launchClone FIRST pkg="+pkg+" act="+activity+" uid="+uid);
            applyAid(uid); // fast, before app reads it
            // quick installed check only (no retry loop delaying launch)
            String chk=sh("pm list packages --user "+uid+" "+pkg);
            if(!chk.contains("package:"+pkg)){
                startUserAndWait(uid);
                if(!installForUser(uid,pkg)){ runOnUiThread(()->toast("Clone app not installed for user "+uid+" \u2014 see Diagnostic Log")); return; }
            }
            shL("switch-user","am switch-user "+uid);
            try{ Thread.sleep(1200); }catch(Exception ignored){}
            String curUser=sh("am get-current-user").trim();
            if(!curUser.equals(String.valueOf(uid))){
                log("switch retry cur="+curUser);
                startUserAndWait(uid);
                shL("switch-user2","am switch-user "+uid);
                try{ Thread.sleep(1500); }catch(Exception ignored){}
                curUser=sh("am get-current-user").trim();
            }
            log("current user="+curUser);
            String out=shL("start-fg","am start --user "+uid+" -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "+pkg+"/"+activity);
            if(out.toLowerCase().contains("error")||out.toLowerCase().contains("exception")){
                out=shL("start-fg2","cmd activity start-activity --user "+uid+" -n "+pkg+"/"+activity);
                if(out.toLowerCase().contains("error")||out.toLowerCase().contains("exception"))
                    out=shL("start-monkey","monkey -p "+pkg+" --user "+uid+" -c android.intent.category.LAUNCHER 1");
            }
            prefs.edit().putBoolean("clone_launched",true).apply();
            final String cu=curUser;
            runOnUiThread(()->toast(cu.equals(String.valueOf(uid))?"Clone open \u2713":"Launch sent (current user="+cu+") \u2014 see Diagnostic Log"));
            // AFTER clone is open: self-install for switch-back + background MAC watcher
            shL("self-install","cmd package install-existing --user "+uid+" "+getPackageName());
            startMacWatcher(cloneMac(uid),uid);
            log("clone launched, MAC watcher running in background");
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
                new Thread(()->{ startMacWatcher(m,uid); runOnUiThread(()->toast("MAC watcher applying "+m+" in background")); }).start(); })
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

    android.graphics.drawable.Icon badgedIcon(String pkg,String label){
        try{
            Drawable d=getPackageManager().getApplicationIcon(pkg);
            int sz=dp(108); Bitmap bmp=Bitmap.createBitmap(sz,sz,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(bmp); d.setBounds(0,0,sz,sz); d.draw(c);
            Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG); ring.setColor(0xFF7C3AED);
            c.drawCircle(sz-dp(22),sz-dp(22),dp(20),ring);
            Paint ring2=new Paint(Paint.ANTI_ALIAS_FLAG); ring2.setColor(Color.WHITE); ring2.setStyle(Paint.Style.STROKE); ring2.setStrokeWidth(dp(3));
            c.drawCircle(sz-dp(22),sz-dp(22),dp(20),ring2);
            Paint t=new Paint(Paint.ANTI_ALIAS_FLAG); t.setColor(Color.WHITE); t.setTextSize(dp(22)); t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextAlign(Paint.Align.CENTER);
            String num=label.replaceAll(".*Clone\\s*","").trim(); if(num.isEmpty()||num.length()>2) num="2";
            c.drawText(num,sz-dp(22),sz-dp(22)+dp(8),t);
            return android.graphics.drawable.Icon.createWithBitmap(bmp);
        }catch(Exception e){ return android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.sym_def_app_icon); }
    }
    void pinCloneShortcut(String label,String pkg,String activity,int uid){
        try{
            if(uid<=0){ toast("Clone missing — shortcut not added"); return; }
            Intent open=new Intent(this,MainActivity.class);
            open.setAction(Intent.ACTION_VIEW);
            open.putExtra("clone_pkg",pkg); open.putExtra("clone_act",activity);
            open.putExtra("clone_uid",uid); open.putExtra("clone_label",label);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            android.content.pm.ShortcutManager sm=getSystemService(android.content.pm.ShortcutManager.class);
            if(sm!=null && sm.isRequestPinShortcutSupported()){
                android.content.pm.ShortcutInfo si=new android.content.pm.ShortcutInfo.Builder(this,"ds_clone_"+uid)
                    .setShortLabel(label).setLongLabel(label+" — Dual Space clone")
                    .setIcon(badgedIcon(pkg,label)).setIntent(open).build();
                sm.requestPinShortcut(si,null); toast("📌 "+label+" shortcut → home screen");
            } else toast("Launcher does not support pinned shortcuts");
        }catch(Exception e){ toast("Shortcut failed: "+e.getMessage()); }
    }
    void addShortcut(String label,String pkg){ toast("Create a clone first — its shortcut is added automatically"); }


    LinearLayout tile(String emoji,String name,String sub,int bg,int fg){
        LinearLayout cell=new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setBackground(cardBg(bg,0xFFE3EAF2)); cell.setPadding(dp(6),dp(14),dp(6),dp(12));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1); cp.setMargins(dp(4),dp(4),dp(4),dp(4)); cell.setLayoutParams(cp);
        TextView e=tv(emoji,34,fg,true); e.setGravity(Gravity.CENTER); cell.addView(e);
        TextView n=tv(name,12,0xFF263238,true); n.setGravity(Gravity.CENTER); n.setMaxLines(2); n.setPadding(0,dp(6),0,0); cell.addView(n);
        TextView s2=tv(sub,9,0xFF90A4AE,false); s2.setGravity(Gravity.CENTER); cell.addView(s2);
        return cell;
    }
    void renderClones(){
        if(cloneBox==null) return;
        cloneBox.removeAllViews();
        Set<String> set=prefs.getStringSet("clones",new HashSet<>());
        Set<String> sec=prefs.getStringSet("secret_uids",new HashSet<>());
        java.util.List<LinearLayout> cells=new ArrayList<>();
        for(String s: new TreeSet<>(set)){
            String[] p=s.split("\\|"); if(p.length<3) continue; final int cuid=(p.length>3)?parseUid(p[3]):-1;
            if(sec.contains(String.valueOf(cuid))) continue;
            LinearLayout cell=new LinearLayout(this); cell.setOrientation(LinearLayout.VERTICAL); cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(cardBg(Color.WHITE,0xFFE3EAF2)); cell.setPadding(dp(6),dp(12),dp(6),dp(10));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1); cp.setMargins(dp(4),dp(4),dp(4),dp(4)); cell.setLayoutParams(cp);
            ImageView iv=new ImageView(this);
            try{ iv.setImageDrawable(getPackageManager().getApplicationIcon(p[0])); }catch(Exception e){}
            FrameLayout wrap=new FrameLayout(this); wrap.addView(iv,new FrameLayout.LayoutParams(dp(56),dp(56)));
            TextView badge=tv(p[1].replaceAll(".*Clone\s*","").trim(),11,Color.WHITE,true);
            badge.setGravity(Gravity.CENTER); badge.setBackground(grad(0xFF2196F3,0xFF1565C0,20));
            wrap.addView(badge,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.BOTTOM|Gravity.END));
            cell.addView(wrap);
            TextView name=tv(p[1],12,0xFF263238,true); name.setGravity(Gravity.CENTER); name.setMaxLines(2); name.setPadding(0,dp(6),0,0); cell.addView(name);
            final int fcuid=cuid;
            cell.setOnClickListener(v->launchClone(p[0],p[2],fcuid));
            cell.setOnLongClickListener(v->{
                new AlertDialog.Builder(this).setTitle(p[1])
                  .setItems(new CharSequence[]{"🏠 Home Screen","📍 Location Edit","✏️ Edit name","🗑 Delete","🔧 One Key Repair","MAC address","Android ID","Clear data","🔒 Secret Zone"},(d,w)->{
                    if(w==0) pinCloneShortcut(p[1],p[0],p[2],fcuid);
                    else if(w==1) storageDialog(p[1],p[0],fcuid);
                    else if(w==2) editCloneName(s,p[0],p[1],p[2],fcuid);
                    else if(w==3) new AlertDialog.Builder(this).setTitle("Delete clone?")
                        .setMessage(p[1]+" data will be removed. Your main app/data will NOT be touched.")
                        .setPositiveButton("Delete",(d2,w2)->new Thread(()->{
                            if(fcuid>0){ sh("pm uninstall --user "+fcuid+" "+p[0]); sh("pm remove-user "+fcuid); }
                            prefs.edit().remove("mac_"+fcuid).remove("aid_"+fcuid).remove("storage_"+fcuid).apply();
                            Set<String> ns=new HashSet<>(prefs.getStringSet("clones",new HashSet<>())); ns.remove(s);
                            prefs.edit().putStringSet("clones",ns).apply();
                            runOnUiThread(()->{ renderClones(); toast("Clone deleted"); });
                        }).start()).setNegativeButton("Cancel",null).show();
                    else if(w==4) oneKeyRepair(p[1],p[0],p[2],fcuid);
                    else if(w==5) macDialog(p[1],fcuid);
                    else if(w==6) aidDialog(p[1],fcuid);
                    else if(w==7) clearCloneData(p[1],p[0],fcuid);
                    else { Set<String> ns=new HashSet<>(prefs.getStringSet("secret_uids",new HashSet<>())); ns.add(String.valueOf(fcuid));
                           prefs.edit().putStringSet("secret_uids",ns).apply(); renderClones(); toast("Moved to Secret Zone 🔒"); }
                  }).show();
                return true;
            });
            cells.add(cell);
        }
        LinearLayout add=tile("+","Add","Clone app",0xFFE3F2FD,0xFF1565C0); add.setOnClickListener(v->showAddApps()); cells.add(add);
        LinearLayout secret=tile("🔒","Secret Zone","PIN protected",Color.WHITE,0xFF37474F); secret.setOnClickListener(v->secretZone()); cells.add(secret);
        LinearLayout vip=tile("👑","Get VIP","FREE now",0xFFFFF8E1,0xFFF9A825); vip.setOnClickListener(v->vipDialog()); cells.add(vip);
        LinearLayout row=null;
        for(int i=0;i<cells.size();i++){
            if(i%4==0){ row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); cloneBox.addView(row); }
            row.addView(cells.get(i));
        }
        if(row!=null){ int rem=(4-(cells.size()%4))%4; for(int i=0;i<rem;i++){ View sp=new View(this);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,1,1); lp.setMargins(dp(4),0,dp(4),0); sp.setLayoutParams(lp); row.addView(sp); } }
    }

    // ---------- In-app live updater (GitHub releases) ----------
    // v1.9: Wi-Fi flap/DNS failures (UnknownHost github.com) must not kill update check.
    // Alternate hosts + retry with backoff; auto check stays silent, toast only on manual.
    static final String[] UPDATE_JSON_URLS={
        "https://raw.githubusercontent.com/Sifat990/dual-space/main/version.json",
        "https://github.com/Sifat990/dual-space/releases/latest/download/version.json",
        "https://cdn.jsdelivr.net/gh/Sifat990/dual-space@main/version.json"
    };
    static final String UPDATE_JSON=UPDATE_JSON_URLS[1];
    int curVersionCode(){ try{ return getPackageManager().getPackageInfo(getPackageName(),0).versionCode; }catch(Exception e){ return 0; } }
    String httpGet(String url) throws Exception{
        java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
        c.setInstanceFollowRedirects(true); c.setConnectTimeout(8000); c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent","DualSpace-Updater");
        c.setRequestProperty("Cache-Control","no-cache");
        int code=c.getResponseCode();
        if(code<200||code>=300){ c.disconnect(); throw new java.io.IOException("HTTP "+code+" "+url); }
        java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream()));
        StringBuilder sb=new StringBuilder(); String line; while((line=r.readLine())!=null) sb.append(line);
        r.close(); c.disconnect(); return sb.toString();
    }
    String fetchUpdateJson() throws Exception{
        Exception last=null;
        long[] backoff={0,2000,5000,10000};
        for(int round=0;round<backoff.length;round++){
            if(backoff[round]>0){ log("update retry in "+(backoff[round]/1000)+"s"); Thread.sleep(backoff[round]); }
            for(String base:UPDATE_JSON_URLS){
                try{
                    String url=base+(base.contains("?")?"&":"?")+"t="+System.currentTimeMillis();
                    String json=httpGet(url);
                    new org.json.JSONObject(json).getInt("versionCode"); // validate
                    log("update json ok via "+base);
                    return json;
                }catch(Exception e){ last=e; log("update try failed "+base+" : "+e); }
            }
        }
        throw last!=null?last:new java.io.IOException("update check failed");
    }
    void checkUpdate(boolean manual){
        new Thread(()->{
            try{
                String json=fetchUpdateJson();
                org.json.JSONObject o=new org.json.JSONObject(json);
                int vc=o.getInt("versionCode"); String vn=o.optString("versionName",""+vc);
                String url=o.getString("download_url"); String notes=o.optString("notes","");
                if(vc>curVersionCode()){
                    notifyUpdate(vn);
                    runOnUiThread(()->new AlertDialog.Builder(this)
                        .setTitle("⬆ Update available — v"+vn)
                        .setMessage(notes+"\n\nDownload and install now?")
                        .setPositiveButton("Update now",(d,w)->downloadUpdate(url,vn))
                        .setNegativeButton("Later",null).show());
                } else if(manual) runOnUiThread(()->toast("You are on the latest version ✓"));
            }catch(Exception e){ if(manual) runOnUiThread(()->toast("Update check failed (network/DNS). Wi-Fi on kore abar Check Update dao.")); log("update check: "+e); }
        }).start();
    }
    void notifyUpdate(String vn){
        try{
            NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(new NotificationChannel("updates","Updates",NotificationManager.IMPORTANCE_DEFAULT));
            Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"updates"):new Notification.Builder(this);
            Intent i=new Intent(this,MainActivity.class);
            PendingIntent pi=PendingIntent.getActivity(this,7,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            nm.notify(7,b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Dual Space update v"+vn+" available")
                .setContentText("Tap to download and install").setContentIntent(pi).setAutoCancel(true).build());
        }catch(Exception ignored){}
    }
    void downloadUpdate(String url,String vn){
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        TextView info=tv("Starting download…",13,Color.WHITE,false);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(20),dp(16),dp(20),dp(8));
        box.addView(bar); box.addView(info);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Downloading v"+vn).setView(box).setCancelable(false).create();
        dlg.show();
        new Thread(()->{
            try{
                java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
                c.setInstanceFollowRedirects(true); c.setRequestProperty("User-Agent","DualSpace-Updater");
                int total=c.getContentLength();
                File out=new File(getExternalFilesDir(null),"update.apk");
                java.io.InputStream in=c.getInputStream(); java.io.FileOutputStream fos=new java.io.FileOutputStream(out);
                byte[] buf=new byte[16384]; int n; long done=0; long t0=System.currentTimeMillis(); long lastUi=0;
                while((n=in.read(buf))>0){ fos.write(buf,0,n); done+=n;
                    long now=System.currentTimeMillis();
                    if(now-lastUi>300){ lastUi=now; final long fd=done; final long el=Math.max(1,now-t0);
                        runOnUiThread(()->{ int pct=total>0?(int)(fd*100/total):0; bar.setProgress(pct);
                            double mb=fd/1048576.0, tot=total>0?total/1048576.0:0, spd=fd/1024.0/(el/1000.0);
                            info.setText(pct+"%  •  "+String.format("%.2f",mb)+(tot>0?(" / "+String.format("%.2f",tot)):"")+" MB  •  "+String.format("%.0f",spd)+" KB/s"); }); }
                }
                fos.close(); in.close();
                runOnUiThread(()->{ dlg.dismiss(); installUpdate(out); });
            }catch(Exception e){ runOnUiThread(()->{ dlg.dismiss(); toast("Download failed: "+e.getMessage()); }); }
        }).start();
    }
    void installUpdate(File apk){
        new AlertDialog.Builder(this).setTitle("Install update?")
            .setMessage("Download complete. Install the new version now?")
            .setPositiveButton("Install",(d,w)->{
                try{
                    android.net.Uri uri=android.net.Uri.parse("content://com.sifat.dualspace.apk/update.apk");
                    Intent i=new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(uri,"application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                }catch(Exception e){
                    new Thread(()->{ String r=sh("pm install -r "+apk.getAbsolutePath());
                        runOnUiThread(()->toast("Root install: "+r.trim())); }).start();
                }
            }).setNegativeButton("Later",null).show();
    }
}
