package org.example.carlinkit.monitor;

import java.util.*;

final class Core {
    static final int[] PERIOD={2,3,5,10,15}, DELAY={0,15,30,60,90}, ZONES={8,28,36};
    static final String[] TYPES={"modem-lte-sub6-pa1","cpu-0-0-usr","cpu-1-0-usr"};
    static final int NA=Integer.MIN_VALUE;

    // На этих трёх входах ожидаются тысячные доли градуса.
    static int temperature(String type, int sensor, String raw) {
        if (!TYPES[sensor].equals(type) || raw==null) return NA;
        try {
            int m=Integer.parseInt(raw.trim());
            return m < -39000 || m > 125000 ? NA : m;
        } catch(NumberFormatException e){return NA;}
    }
    static String degrees(int m){
        return m==NA ? "N/A" : String.valueOf(Math.round(m/100f)/10f);
    }
    static int snap(int v,int span,int radius){
        int x=Math.max(0,Math.min(span,v));
        if(Math.min(x,span-x)>=radius)return x;
        return x<=span-x?0:span;
    }
    static int pixel(float fraction,int span){
        return Math.max(0,Math.min(span,Math.round(fraction*span)));
    }
    static float fraction(int px,int span){
        return span<=0 ? 0 : Math.max(0,Math.min(1,px/(float)span));
    }
    static int used(long total,long available){
        return total<=0 || available<0 || available>total ? -1 : Math.round(100f*(total-available)/total);
    }
    static final class Cpu {
        long total=-1,idle;
        int read(String line){
            try {
                StringTokenizer s=new StringTokenizer(line);
                if(!"cpu".equals(s.nextToken())) throw new IllegalArgumentException();
                long t=0,i=0;
                for(int n=0;n<8;n++){
                    long v=Long.parseLong(s.nextToken());
                    if(v<0) throw new IllegalArgumentException();
                    t+=v;
                    if(n==3 || n==4)i+=v;
                }
                long dt=t-total,di=i-idle;
                int value=total<0 ? -1 : used(dt,di);
                total=t; idle=i;
                return value;
            } catch(RuntimeException e){total=-1;return -1;}
        }
    }
    static final class Heat {
        int level=-1, pending=-1;
        long since;
        int update(int m,int[] limits,long now){
            if(m==NA){level=pending=-1;return -1;}
            int next=Math.max(0,level);
            while(next<3 && m>=limits[next]*1000)next++;
            while(next>0 && m<(limits[next-1]*1000-2500))next--;
            if(level<0 || next==level){level=next;pending=-1;}
            else if(pending!=next){pending=next;since=now;}
            else if(now-since>=2000){level=next;pending=-1;}
            return level;
        }
    }
    static final class Stats {
        long sum,count,last;
        int min=NA,max=NA,peak=-1,current=NA;
        void add(int m,int status,long now){
            current=m;
            peak=Math.max(peak,status);
            if(m==NA)return;
            if(count==0 || m<min)min=m;
            max=Math.max(max,m);sum+=m;count++;last=now;
        }
        int mean(){return count==0 ? NA : (int)(sum/count);}
        int fresh(long now,long period){return now-last>period*2 ? NA : current;}
    }
    static boolean polling(boolean running,boolean awake,boolean ready){return running && awake && ready;}
    static int mask(boolean cpu,boolean ram,boolean avail,boolean status){
        return (cpu?1:0) | (ram||avail?2:0) | (status?4:0);
    }
}
