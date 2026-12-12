package io.github.leowood2000.mforcesleep;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.regex.*;

public class MainActivity extends Activity {
    private static final String DUMP="dumpsys activity service com.miui.powerkeeper/.statemachine.PowerStateMachineService ";
    private static final int INK=0xff12243b, SUB=0xff475d77, GREEN=0xff006c54, ALERT=0xffa54212;
    private static final Pattern CHECK=Pattern.compile("(\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d).*reason=enter_night.*foreignSim=(\\d+) foreignNet=(\\d+)");
    private TextView state,details,sim,slots,previous,summary;
    private LinearLayout list;
    private Button enter,exit,refresh;
    private boolean running;
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private LinearLayout box(LinearLayout parent,int color){
        LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16),dp(12),dp(16),dp(12));
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(18));v.setBackground(bg);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);parent.addView(v,lp);return v;
    }
    private TextView label(LinearLayout v,String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setPadding(0,dp(3),0,dp(3));v.addView(t);return t;
    }
    private Button button(LinearLayout v,String title,String action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setOnClickListener(x->run(action));v.addView(b);return b;
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xffeff3f8);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(18),dp(16),dp(30));scroll.addView(root);
        label(root,"mForceSleep",27,INK);
        LinearLayout top=box(root,INK);
        state=label(top,"正在检查模块…",22,0xffffffff);
        details=label(top,"",14,0xffd2e2f7);
        refresh=button(top,"刷新状态与记录","status");
        LinearLayout card=box(root,0xffffffff);
        label(card,"23:00 睡眠检查  /  SIM 卡",14,SUB);
        sim=label(card,"正在读取…",18,INK);
        slots=label(card,"",14,SUB);
        previous=label(card,"",13,SUB);
        LinearLayout actions=box(root,0xffffffff);
        enter=button(actions,"立即进入小米睡眠","enter");
        exit=button(actions,"恢复正常状态","exit");
        label(actions,"会息屏，可能断网并暂停定位。亮屏后由系统恢复。",13,SUB);
        LinearLayout log=box(root,0xffffffff);
        label(log,"最近 10 次睡眠",20,INK);
        summary=label(log,"",16,GREEN);
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);log.addView(list);
        label(log,"按 PowerKeeper 进入和恢复记录配对，含自动和手动睡眠。时长不代表 CPU 深睡时间。耗电按系统整数电量估算，充电、回升或数据不全的记录不计入累计。",13,SUB);
        label(root,"首次使用请在 LSPosed 启用模块，仅勾选「电量与性能」，重启后授予 Root。",13,SUB);
        setContentView(scroll);render(cached());
    }
    @Override protected void onResume(){super.onResume();run("status");}
    private History cached(){
        History h=new History();h.load(getPreferences(0).getString("rows",""));return h;
    }
    private static String stamp(long ms,String format){
        return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(format));
    }
    private void render(History h){
        list.removeAllViews();int sum=0,count=0;long seconds=0;
        for(History.Session r:h.rows.values()){
            long duration=(r.end-r.start)/1000;seconds+=duration;
            if(r.counted()){count++;sum+=r.from-r.to;}
            String end=stamp(r.start,"yyyyMMdd").equals(stamp(r.end,"yyyyMMdd"))?"HH:mm:ss":"MM/dd HH:mm:ss";
            label(list,stamp(r.start,"MM/dd  HH:mm:ss")+" → "+stamp(r.end,end),15,INK);
            String energy=!r.known()?"电量未知":r.from+"% → "+r.to+"%  ·  "+(r.plugged?"充电期间":r.counted()?"耗电 "+(r.from-r.to)+"%":"电量回升");
            label(list,duration/60+" 分 "+duration%60+" 秒   "+energy,13,SUB);
            View line=new View(this);line.setBackgroundColor(0xffe5ebf2);list.addView(line,-1,dp(1));
        }
        summary.setText(h.rows.isEmpty()?"还没有可配对的睡眠记录":h.rows.size()+" 次  ·  "+seconds/3600+" 小时 "+seconds/60%60+" 分 "+seconds%60+" 秒\n"+(count==0?"累计耗电未知":"累计耗电 "+sum+"%（计入 "+count+" 次）"));
    }
    private static String at(String[] a,int i){return i>=a.length||a[i].isEmpty()?"空":a[i];}
    private void cards(String raw,String dump){
        String[] values=raw.split("\n",-1);
        if(values.length<2){sim.setText("无法读取 SIM 状态");sim.setTextColor(ALERT);slots.setText("");previous.setText("");return;}
        String risk=History.risk(values[0],values[1]);
        sim.setText(risk);sim.setTextColor(risk.startsWith("当前")?GREEN:ALERT);
        String[] a=values[0].split(",",-1),b=values[1].split(",",-1);
        StringBuilder text=new StringBuilder();
        for(int i=0;i<Math.max(a.length,b.length);i++)
            text.append("卡槽 ").append(i+1).append("    SIM ").append(at(a,i)).append("    网络 ").append(at(b,i)).append('\n');
        slots.setText(text+"仅预判外卡条件。空值不计入，停用卡槽若仍返回非 460 代码，也可能阻止自动睡眠。");
        Matcher m=CHECK.matcher(dump);String last="暂无 PowerKeeper 检查记录";
        while(m.find())last="上次检查 "+m.group(1).replace('T',' ')+"\n外卡 "+m.group(2)+"  ·  境外网络 "+m.group(3)+"（含手动触发）";
        previous.setText(last);
    }
    private void run(String action){
        if(running)return;
        running=true;enter.setEnabled(false);exit.setEnabled(false);refresh.setEnabled(false);
        state.setText("正在检查…");details.setText("");sim.setText("正在读取…");slots.setText("");previous.setText("");
        new Thread(()->{
            String info="",raw="",dump="",note="";
            History history=cached();
            try{
                if(!shell("id -u").trim().equals("0"))throw new IOException("未获得 Root 权限");
                info=shell(DUMP+"--mfs-status");
                if(info.contains("MFS hook=ready")&&!info.contains("busy=true")&&!action.equals("status")){
                    if(action.equals("enter"))shell("input keyevent 223");
                    String response=shell(DUMP+"--mfs-"+action);
                    Thread.sleep(1200);
                    info=shell(DUMP+"--mfs-status");
                    if(!response.contains("MFS QUEUED")||action.equals("enter")!=info.contains("asleep=true"))note="\n操作未确认，请刷新状态";
                }
                raw=shell("getprop gsm.sim.operator.numeric; getprop gsm.operator.numeric");
                dump=shell(DUMP+"| grep -E 'applySleepConfig|restoreSleepConfig|reason=enter_night' || true");
                if(history.scan(dump)){
                    Process p=process("dumpsys batterystats --checkin --history | grep ',h,'");
                    try(BufferedReader reader=new BufferedReader(new InputStreamReader(p.getInputStream()))){
                        history.battery(reader);
                    }finally{p.destroy();}
                }
                getPreferences(0).edit().putString("rows",history.save()).apply();
            }catch(Exception e){note="\n读取未完成，请检查 Root 授权和系统服务";}
            final String status=info,props=raw,events=dump,msg=note;
            runOnUiThread(()->{
                if(isDestroyed())return;
                boolean ready=status.contains("MFS hook=ready"),busy=status.contains("busy=true"),asleep=status.contains("asleep=true");
                state.setText(!ready?"模块未就绪":busy?"正在切换":asleep?"睡眠策略生效中":"当前未进入睡眠");
                details.setText((ready?"Root 已授权  ·  模块已加载":"请核对 Root 和 LSPosed 作用域")+"  ·  "+stamp(System.currentTimeMillis(),"HH:mm:ss")+msg);
                cards(props,events);render(history);
                enter.setEnabled(ready&&!busy&&!asleep);exit.setEnabled(ready&&!busy);
                running=false;refresh.setEnabled(true);
            });
        }).start();
    }
    private Process process(String cmd)throws IOException{
        return new ProcessBuilder("su","-c",cmd).redirectErrorStream(true).start();
    }
    private String shell(String cmd)throws Exception{
        Process p=process(cmd);
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
        try(InputStream in=p.getInputStream()){while((n=in.read(buf))!=-1)out.write(buf,0,n);}
        if(p.waitFor()!=0)throw new IOException("命令失败");
        return out.toString("UTF-8");
    }
}
