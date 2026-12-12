package io.github.leowood2000.mforcesleep;

import java.io.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;

final class History {
    static final Pattern LOG=Pattern.compile("(\\d{4}-\\d\\d-\\d\\dT[0-9:.]+) - (apply|restore)SleepConfig index=(\\d+)");
    static final Pattern FIELD=Pattern.compile(",(Bl|Bp)=([^,]+)");
    static final class Session {
        long start,end;
        int from=-1,to=-1;
        boolean plugged;
        Session(long a,long b){ start=a; end=b; }
        boolean known(){return from>=0 && to>=0;}
        boolean counted(){return known() && !plugged && from>=to;}
        String encode(){return start+","+end+","+from+","+to+","+plugged;}
    }
    final TreeMap<Long,Session> rows=new TreeMap<>(Collections.reverseOrder());
    void load(String cache){
        for(String line:cache.split("\n")){
            String[] a=line.split(",");
            if(a.length!=5) continue;
            Session r=new Session(Long.parseLong(a[0]),Long.parseLong(a[1]));
            r.from=Integer.parseInt(a[2]); r.to=Integer.parseInt(a[3]); r.plugged=Boolean.parseBoolean(a[4]);
            rows.put(r.start,r);
        }
    }
    String save(){
        StringBuilder out=new StringBuilder();
        for(Session r:rows.values()) out.append(r.encode()).append('\n');
        return out.toString();
    }
    boolean scan(String dump){
        Matcher m=LOG.matcher(dump);
        long start=0; String index="";
        while(m.find()){
            long t=LocalDateTime.parse(m.group(1)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if(m.group(2).equals("apply")){ start=t; index=m.group(3); }
            else {
                if(start>0 && t>start && index.equals(m.group(3))) rows.putIfAbsent(start,new Session(start,t));
                start=0;
            }
        }
        while(rows.size()>10)rows.pollLastEntry();
        for(Session r:rows.values()) if(!r.known())return true;
        return false;
    }
    // Checkin history uses elapsed time deltas, periodically anchored to wall time.
    void battery(BufferedReader input) throws IOException {
        long time=0;
        int level=-1,plug=-1;
        ArrayList<Session> pending=new ArrayList<>();
        for(Session r:rows.values()) if(!r.known())pending.add(r);
        String line;
        while((line=input.readLine())!=null){
            int p=line.indexOf(",h,");
            if(p<0)continue;
            int a=p+3,b=a; if(b<line.length() && line.charAt(b)=='-')b++;
            while(b<line.length() && Character.isDigit(line.charAt(b)))b++;
            if(a==b)continue;
            long prev=time;
            time+=Long.parseLong(line.substring(a,b));
            if(line.contains(":SHUTDOWN")||line.contains(":START")||line.contains(":RESET:")){
                level=plug=-1; prev=time=0;
                for(Session r:pending)if(!r.known())r.from=-1;
            }
            int anchor=line.indexOf(":TIME:");
            if(anchor>=0){
                long actual=Long.parseLong(line.substring(anchor+6).split(",")[0]);
                if(Math.abs(actual-time)>2000){
                    prev=0;
                    for(Session r:pending)if(!r.known())r.from=-1;
                }
                time=actual;
            }
            for(Session r:pending){
                if(r.known()||prev<=0||level<0||plug<0)continue;
                if(prev<=r.start && time>r.start){r.from=level;r.plugged=plug!=0;}
                if(r.from>=0 && prev<=r.end && time>r.start && plug!=0)r.plugged=true;
                if(r.from>=0 && prev<=r.end && time>r.end)r.to=level;
            }
            if(line.contains(",Bl=")||line.contains(",Bp=")){
                Matcher m=FIELD.matcher(line);
                while(m.find()){
                    if(m.group(1).equals("Bl"))level=Integer.parseInt(m.group(2));
                    else plug=m.group(2).equals("n")?0:1;
                }
            }
        }
        for(Session r:pending)if(!r.known())r.from=-1;
    }
    static String risk(String sim,String net){
        if(sim.trim().isEmpty()||sim.replace(",","").isEmpty())return "未读到 SIM 运营商，无法判断";
        String[] cards=sim.split(",",-1), networks=net.split(",",-1);
        for(int i=0;i<cards.length;i++){
            if(cards[i].isEmpty())continue;
            if(!cards[i].startsWith("460"))return "风险 · 卡槽 "+(i+1)+" 被识别为外卡";
            if(i<networks.length && !networks[i].isEmpty() && !networks[i].startsWith("460"))
                return "风险 · 卡槽 "+(i+1)+" 使用境外网络";
        }
        return "当前未发现外卡或境外网络";
    }
}
