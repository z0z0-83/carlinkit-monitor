package org.example.carlinkit.monitor;

import java.io.*;
import static org.example.carlinkit.monitor.Core.*;
public class Checks {
    static int count;
    static void test(boolean ok){if(!ok)throw new AssertionError("Проверка "+(count+1));count++;}
    public static void main(String[] args)throws Exception{
        test(temperature(TYPES[0],0,"31000")==31000);
        test(temperature(TYPES[1],1,"-5500")==-5500);
        for(String bad:new String[]{"-40000","-273000","125001","",null,"1.7","не число"})
            test(temperature(TYPES[1],1,bad)==NA);
        test(temperature(TYPES[0],1,"37000")==NA);
        Cpu c=new Cpu();
        test(c.read("cpu 10 0 0 30 0 0 0 0")==-1);
        test(c.read("cpu 30 0 0 80 10 0 0 0 17 0")==25);
        test(c.read("cpu 30 0 0 80 10 0 0 0")==-1);
        test(c.read(null)==-1);
        test(used(8000,2000)==75 && used(0,0)==-1 && used(1,2)==-1);
        Stats s=new Stats();s.add(37000,1,100);s.add(33000,0,200);
        test(s.fresh(10201,5000)==NA && s.fresh(10201,10000)==33000);
        s.add(NA,-1,300);test(s.mean()==35000 && s.peak==1 && s.max==37000 && s.min==33000 && s.current==NA);
        Heat h=new Heat();int[] t={55,65,75};
        test(h.update(54000,t,0)==0 && h.update(55000,t,10)==0 && h.update(55000,t,2010)==1);
        test(h.update(53000,t,5000)==1 && h.update(52000,t,6000)==1 && h.update(52000,t,8000)==0);
        test(h.update(81000,t,9000)==0 && h.update(82000,t,12000)==3 && h.update(NA,t,15000)==-1);
        for(int w:new int[]{360,720,1280,1920})for(float dpi:new float[]{106,160,238,320}){
            int span=w-Math.round(94*dpi/160);
            test(pixel(fraction(450,900),span)==Math.round(span*.5f));
            test(pixel(2,span)==span && pixel(-1,span)==0 && fraction(0,0)==0);
        }
        test(mask(false,false,false,false)==0 && mask(false,false,true,false)==2 && mask(true,true,true,true)==7);
        test(!polling(false,true,true)&&!polling(true,false,true)&&!polling(true,true,false)&&polling(true,true,true));
        test(PERIOD[2]==5 && PERIOD[0]==2 && PERIOD[4]==15 && DELAY[3]==60);
        Journal j=new Journal(new File(args[0]));j.clear();j.write(1,"нет");test(!j.current.exists());
        j.enable(0,15);
        for(int i=0;i<420;i++)j.write(i,"1".repeat(1000));
        test(j.current.length()<=Journal.LIMIT && j.previous.length()<=Journal.LIMIT && j.previous.exists());
        long len=j.current.length();j.write(900000,"нет");test(len==j.current.length());
        ByteArrayOutputStream out=new ByteArrayOutputStream();j.export(out);test(out.size()>len && out.size()<=2*Journal.LIMIT);
        j.clear();test(!j.current.exists()&&!j.previous.exists());
        android.content.Context ctx=new android.content.Context();
        Options a=new Options(ctx);
        test(a.mask==0 && !a.peak && a.period==5000 && a.lock && a.sensor==0);
        ctx.stored.put("period",4);ctx.stored.put("sensor",2);ctx.stored.put("theme",2);
        ctx.stored.put("free",true);ctx.stored.put("t20",66);
        Options b=new Options(ctx);
        test(b.mask==2 && b.period==15000 && b.limits[0]==66 && !b.light);
        ctx.stored.put("sensor",0);ctx.uiMode=16;
        Options restored=new Options(ctx);
        test(restored.limits[0]==55 && restored.light && restored.period==15000);
        for(int i=0;i<16;i++){
            boolean cpu=(i&1)>0,ram=(i&2)>0,free=(i&4)>0,status=(i&8)>0;
            ctx.stored.put("cpu",cpu);ctx.stored.put("ram",ram);ctx.stored.put("free",free);ctx.stored.put("status",status);
            Options cfg=new Options(ctx);
            test(((cfg.mask&1)>0)==cpu && ((cfg.mask&2)>0)==(free||ram) && ((cfg.mask&4)>0)==status);
        }
        test(snap(7,100,8)==0 && snap(8,100,8)==8);
        test(snap(93,100,8)==100 && snap(92,100,8)==92);
        test(snap(2,100,0)==2 && snap(5,6,8)==6 && snap(0,0,8)==0);
        test(a.temp&&a.full&&a.align==1&&a.hold==1000&&a.snap==8);
        ctx.stored.put("lock",false);test(new Options(ctx).touch==0);
        ctx.stored.put("touch",1);test(!new Options(ctx).lock&&new Options(ctx).touch==1);
        ctx.stored.put("touch",2);test(new Options(ctx).lock);
        System.out.println("JVM OK: "+count);
    }
}
