package io.github.leowood2000.mforcesleep;

import java.io.*;
import java.util.*;

public class HistoryTest {
    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        History h=new History();
        StringBuilder s=new StringBuilder("2026-12-01T00:00:00 - restoreSleepConfig index=0\n");
        for(int d=1;d<=12;d++){
            s.append(String.format(Locale.ROOT,"2026-12-%02dT23:59:00 - applySleepConfig index=0%n2026-12-%02dT00:01:00 - restoreSleepConfig index=0%n",d,d+1));
        }
        s.append("2026-12-13T23:59:00 - applySleepConfig index=0\n");
        h.scan(s.toString());
        History.Session r=h.rows.firstEntry().getValue();
        assert h.rows.size()==10 && r.end-r.start==120000;
        long t=r.start-5000;
        h.battery(new BufferedReader(new StringReader("9,h,0:TIME:"+t+"\n9,h,0,Bl=54,Bp=n\n9,h,6000,Bl=53\n9,h,120000,Bl=52\n")));
        assert r.counted() && r.from==54 && r.to==53;
        assert !h.rows.lastEntry().getValue().known();
        History restored=new History();restored.load(h.save());restored.scan(s.toString());
        assert restored.save().equals(h.save());
        assert History.risk("46000,21401","46000,").startsWith("风险");
        assert History.risk("46000,","46000,").startsWith("当前");
        assert History.risk("46000,","21401,").startsWith("风险");
        assert History.risk(",","").contains("无法判断");
        System.out.println("HistoryTest OK");
    }
}
