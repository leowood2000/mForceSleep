package io.github.leowood2000.mforcesleep;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Gravity;
import android.graphics.Typeface;
import android.widget.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

public class MainActivity extends Activity {
    private static final String DUMP="dumpsys activity service com.miui.powerkeeper/.statemachine.PowerStateMachineService ";
    private static final int INK=0xff12243b, SUB=0xff475d77, GREEN=0xff006c54, ALERT=0xffa54212;
    private TextView state,details,sim,summary;
    private LinearLayout list;
    private TextView total,elapsed;
    private Button enter,exit,refresh,reset;
    private boolean running, resumed, refreshPending;
    private String displayedRows;
    private void primary(Button button,int color){
        button.setTextSize(19);
        strong(button);
        button.setTextColor(0xffffffff);
        button.setMinHeight(dp(56));
        button.setBackgroundTintList(null);
        GradientDrawable shape=new GradientDrawable();
        shape.setCornerRadius(dp(15));
        shape.setColor(android.content.res.ColorStateList.valueOf(color));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x44ffffff),shape,null));
        button.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(58)));
    }
    private boolean interactive(){
        return getSystemService(android.os.PowerManager.class).isInteractive();
    }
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
        refresh=button(top,"手动刷新","status");
        refresh.setTextColor(0xffc4e0ff);
        refresh.setBackgroundColor(0xff25425f);
        refresh.setTextSize(15);
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(row);
        sim=label(row,"foreignSim=—",17,0xffffffff);
        sim.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        reset=button(row,"复位","reset");
        reset.setLayoutParams(new LinearLayout.LayoutParams(dp(82),dp(48)));
        reset.setTextColor(0xffc4e0ff);
        reset.setBackgroundColor(0xff25425f);
        reset.setVisibility(View.GONE);
        LinearLayout actions=box(root,0xffffffff);
        enter=button(actions,"立即进入小米睡眠","enter");
        primary(enter,0xff1557d6);
        exit=button(actions,"手动恢复正常状态","exit");
        primary(exit,0xffa54212);
        exit.setVisibility(View.GONE);
        label(actions,"会息屏，可能断网并暂停定位。亮屏后由系统恢复。",13,SUB);
        LinearLayout log=box(root,0xffffffff);
        strong(label(log,"最近 10 次睡眠",19,INK));
        LinearLayout stats=box(log,0xffedf5ff);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout left=column(stats);
        label(left,"累计耗电",13,SUB);
        total=strong(label(left,"—",26,0xff124992));
        LinearLayout right=column(stats);
        label(right,"总时长",13,SUB);
        elapsed=strong(label(right,"—",19,INK));
        stats.setGravity(Gravity.CENTER_VERTICAL);
        summary=label(log,"",13,SUB);
        list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);log.addView(list);
        label(log,"按 PowerKeeper 进入和恢复记录配对，含自动和手动睡眠。时长不代表 CPU 深睡时间。耗电按系统整数电量估算，充电、回升或数据不全的记录不计入累计。",13,SUB);
        label(root,"已有可用 Hook 时只需授权 Root。请勿同时启用两个版本的模块。",13,SUB);
        setContentView(scroll);render(cached());
    }
    @Override protected void onResume(){
        super.onResume();
        resumed=true;
        exit.setVisibility(View.GONE);
        enter.setVisibility(View.VISIBLE);
        enter.setEnabled(false);
        enter.setAlpha(0.45f);
        refresh.setEnabled(false);
        state.setText("正在确认状态…");
        if(running)refreshPending=true;
        else run("resume");
    }
    @Override protected void onPause(){
        resumed=false;refreshPending=false;
        super.onPause();
    }
    private History cached(){
        History h=new History();h.load(getPreferences(0).getString("rows",""));return h;
    }
    private static String stamp(long ms,String format){
        return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(format));
    }
    private TextView strong(TextView t){
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private LinearLayout column(LinearLayout row){
        LinearLayout col=new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col,new LinearLayout.LayoutParams(0,-2,1f));
        return col;
    }
    private static String durationText(long sec){
        if(sec==0)return "不足 1 秒";
        if(sec>=3600)return sec/3600+"小时"+sec/60%60+"分";
        return (sec>=60?sec/60+"分":"")+sec%60+"秒";
    }
    private void render(History h){
        String rows=h.save();
        if(rows.equals(displayedRows))return;
        displayedRows=rows;
        list.removeAllViews();
        int sum=0,count=0;long millis=0;
        for(History.Session r:h.rows.values()){
            long duration=r.end-r.start;
            millis+=duration;
            int loss=r.from-r.to;
            if(r.counted()){count++;sum+=loss;}
            View line=new View(this);
            line.setBackgroundColor(0xffdce5ee);list.addView(line,-1,dp(1));
            LinearLayout row=new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0,dp(8),0,dp(8));list.addView(row);
            LinearLayout left=column(row);
            strong(label(left,durationText(duration/1000),18,INK));
            String end=stamp(r.start,"yyyyMMdd").equals(stamp(r.end,"yyyyMMdd"))?"HH:mm:ss":"MM/dd HH:mm:ss";
            label(left,stamp(r.start,"MM/dd  HH:mm:ss")+" – "+stamp(r.end,end),13,SUB);
            LinearLayout right=new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.END);
            row.addView(right,new LinearLayout.LayoutParams(-2,-2));
            String result=!r.known()?"电量未知":r.plugged?"充电期间":r.counted()?"耗电 "+loss+"%":"电量回升";
            int color=r.counted()?(loss==0?GREEN:ALERT):SUB;
            strong(label(right,result,r.counted()?19:15,color));
            label(right,r.known()?r.from+"% → "+r.to+"%":"不计入",13,SUB);
        }
        total.setText(count==0?"—":sum+"%");
        elapsed.setText(h.rows.isEmpty()?"—":durationText(millis/1000));
        summary.setText(h.rows.isEmpty()?"暂无完整睡眠记录":"共 "+h.rows.size()+" 次睡眠  ·  "+count+" 次计入耗电");
    }
    private void run(String action){
        if(running)return;
        final boolean control=action.equals("enter")||action.equals("exit");
        running=true;reset.setEnabled(false);enter.setEnabled(false);exit.setEnabled(false);refresh.setEnabled(false);
        if(control)state.setText("正在切换…");
        new Thread(()->{
            String info="",dump="",note="";
            History history=cached();
            try{
                // The activity can resume before PowerKeeper handles screen_on.
                if(action.equals("resume"))Thread.sleep(700);
                if(!shell("id -u").trim().equals("0"))throw new IOException("未获得 Root 权限");
                info=shell(DUMP+"--mfs-status");
                if(action.equals("reset") && info.contains("MFS hook=ready") && History.foreignSim(info).equals("1")){
                    String ack=shell(DUMP+"--mfs-reset");
                    info=shell(DUMP+"--mfs-status");
                    note=ack.contains("MFS RESET OK") && History.foreignSim(info).equals("0")
                        ?"\n外卡计数已复位":"\n复位未确认，请刷新或重新加载模块";
                }
                if(control && info.contains("MFS hook=ready") && !info.contains("busy=true")
                        && action.equals("exit")==info.contains("asleep=true")){
                    if(action.equals("enter"))shell("input keyevent 223");
                    String response=shell(DUMP+"--mfs-"+action);
                    Thread.sleep(1200);
                    info=shell(DUMP+"--mfs-status");
                    if(!response.contains("MFS QUEUED")||action.equals("enter")!=info.contains("asleep=true"))note="\n操作未确认，请刷新状态";
                }
                if(interactive() && (info.contains("asleep=true") || info.contains("busy=true"))){
                    info="";
                    Thread.sleep(1200);
                    info=shell(DUMP+"--mfs-status");
                }
                if(!action.equals("enter") && interactive()){
                    dump=shell(DUMP+"| grep -E 'applySleepConfig|restoreSleepConfig' || true");
                    if(history.scan(dump)){
                        Process p=process("dumpsys batterystats --checkin --history | grep ',h,'");
                        try(BufferedReader reader=new BufferedReader(new InputStreamReader(p.getInputStream()))){
                            history.battery(reader);
                        }finally{p.destroy();}
                    }
                    getPreferences(0).edit().putString("rows",history.save()).apply();
                }
            }catch(Exception e){note="\n读取未完成，请检查 Root 授权和系统服务";}
            final String status=info,msg=note;
            runOnUiThread(()->{
                if(isDestroyed())return;
                running=false;
                if(!resumed)return;
                if(refreshPending){
                    refreshPending=false;
                    run("resume");
                    return;
                }
                boolean ready=status.contains("MFS hook=ready"),busy=status.contains("busy=true"),asleep=status.contains("asleep=true");
                state.setText(!ready?"模块未就绪":busy?"正在切换":asleep?"睡眠策略生效中":"当前未进入睡眠");
                details.setText((ready?"Root 已授权  ·  模块已加载":"请核对 Root 和 LSPosed 作用域")+"  ·  "+stamp(System.currentTimeMillis(),"HH:mm:ss")+msg);
                String result=History.foreignSim(status);
                sim.setText("foreignSim="+result);
                reset.setVisibility(ready && result.equals("1") ? View.VISIBLE : View.GONE);
                reset.setEnabled(!busy && !asleep);
                sim.setTextColor(result.equals("0")?0xff85efc7:result.equals("—")?0xffd2e2f7:0xffffb284);
                render(history);
                boolean recover=ready && asleep && !busy && interactive();
                enter.setVisibility(recover?View.GONE:View.VISIBLE);
                exit.setVisibility(recover?View.VISIBLE:View.GONE);
                enter.setEnabled(ready&&!busy&&!recover);
                enter.setAlpha(enter.isEnabled()?1f:0.45f);
                exit.setEnabled(recover&&!busy);
                refresh.setEnabled(true);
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
