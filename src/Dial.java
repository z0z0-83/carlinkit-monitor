package org.example.carlinkit.monitor;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Arrays;

final class Dial extends View {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Options o;
    private final float font,small,pad,gap,spacing,line,icon,unit,main,mainH,blockW,blockH,fit;
    private final float[] columns;
    private final int count;
    private String value="N/A";
    private String[] extras={};
    private int level=-1;

    Dial(Context c,Options options,int maxW,int maxH){
        super(c);
        o=options;
        float dp=getResources().getDisplayMetrics().density;
        font=dp*o.get("scale",100)/100f*o.get("font",22)*(o.style==2?1.32f:o.style==3?.88f:1f);
        small=o.temp?font*.57f:font*.77f;
        pad=dp*o.get("padding",3);gap=dp*o.get("gap",2);
        spacing=font*.25f;
        ink.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        ink.setFontFeatureSettings("tnum");
        icon=o.icon?font*.64f:0;
        unit=o.unit?width("°C",font*.72f):0;
        // Три разряда покрывают диапазон от −39 до 125. Размер не зависит от отсчёта.
        main=o.temp?icon+Math.max(width("888",font)+unit,width("N/A",font)):0;
        mainH=o.temp?font*(o.icon?1.06f:.89f):0;
        line=small*1.04f;
        String[] limits=labels(100,100,8888,-1,125000);
        count=limits.length;
        columns=new float[o.vertical?1:(count+1)/2];
        for(int i=0;i<count;i++){
            int k=o.vertical?0:i/2;
            columns[k]=Math.max(columns[k],width(limits[i],small));
        }
        float w=main,h=mainH;
        if(o.vertical){
            w=Math.max(w,columns[0]);
            h+=count*line+Math.max(0,count-(o.temp?0:1))*gap;
        }else{
            for(float col:columns)w+=col+(w>0?spacing:0);
            h=Math.max(h,count==0?0:count==1?line:2*line+gap);
        }
        blockW=w+2*pad;blockH=h+2*pad;
        fit=Math.min(1,Math.min(maxW/blockW,maxH/blockH));
        setMinimumWidth(Math.min(maxW,(int)Math.ceil(blockW*fit)));
        setMinimumHeight(Math.min(maxH,(int)Math.ceil(blockH*fit)));
    }
    @Override protected void onMeasure(int w,int h){setMeasuredDimension(getMinimumWidth(),getMinimumHeight());}
    static String percent(int x){return x<0?"N/A":x+"%";}
    static String number(int x){return x==Core.NA?"N/A":String.valueOf(Math.round(x/1000f));}
    private String[] labels(int cpu,int ram,int free,int status,int peak){
        String[] x=new String[(o.cpu?1:0)+(o.ram?1:0)+(o.free?1:0)+(o.status?1:0)+(o.peak?1:0)];
        int i=0;
        if(o.cpu)x[i++]="ЦП "+percent(cpu);
        if(o.ram)x[i++]="ОЗУ "+percent(ram);
        if(o.free)x[i++]="Дост. "+(free<0?"N/A":free+" МиБ");
        if(o.status)x[i++]="Тепло "+(status<0?"N/A":status);
        if(o.peak)x[i]="Макс. "+number(peak);
        return x;
    }
    void show(int m,int band,int cpu,int ram,int free,int status,int peak){
        String n=o.temp?number(m):"";
        String[] x=labels(cpu,ram,free,status,peak);
        if(n.equals(value)&&band==level&&Arrays.equals(x,extras))return;
        value=n;level=band;extras=x;invalidate();
    }
    private float width(String s,float size){ink.setTextSize(size);return ink.measureText(s);}
    private float offset(float space){return space*(o.vertical?o.align:1)*.5f;}
    private void label(Canvas c,String s,float x,float y,float size,int color){
        ink.setTextSize(size);ink.setColor(color);
        c.drawText(s,x,y-(ink.ascent()+ink.descent())/2,ink);
    }
    private void thermometer(Canvas c,float x,float y,int color){
        c.save();c.translate(x+font*.25f,y);c.scale(font,font);
        ink.setColor(color);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(.078f);
        ink.setStrokeCap(Paint.Cap.ROUND);
        Path p=new Path();p.moveTo(-.12f,.09f);p.lineTo(-.12f,-.32f);
        p.arcTo(-.12f,-.44f,.12f,-.20f,180,180,false);
        p.lineTo(.12f,.09f);p.arcTo(-.21f,.05f,.21f,.47f,-55,290,false);
        c.drawPath(p,ink);c.drawLine(0,-.12f,0,.26f,ink);
        ink.setStyle(Paint.Style.FILL);c.drawCircle(0,.26f,.094f,ink);c.restore();
    }
    @Override protected void onDraw(Canvas c){
        c.scale(fit,fit);
        int base=o.text(),heat=level<0||o.mode==3?base:o.colors[level];
        ink.setColor(o.light?0xffedf5ff:0xff101924);
        ink.setAlpha(o.background()*255/100);
        float radius=Math.min(font*.42f,pad+font*.13f);
        c.drawRoundRect(0,0,blockW,blockH,radius,radius,ink);
        if(o.temp){
            float y=o.vertical?pad+mainH/2:blockH/2;
            float digits=width(value,font);
            boolean degree=o.unit&&!value.equals("N/A");
            float x=pad+offset((o.vertical?blockW-2*pad:main)-icon-digits-(degree?unit:0));
            if(o.icon)thermometer(c,x,y,o.mode==1?base:heat);
            label(c,value,x+icon,y,font,o.mode==0?base:heat);
            if(degree)label(c,"°C",x+icon+digits,y-font*.08f,font*.72f,o.mode==2?heat:base);
        }
        float left=pad+main+(o.temp?spacing:0);
        for(int i=0;i<extras.length;i++){
            float x,y;
            if(o.vertical){
                x=pad+offset(blockW-2*pad-width(extras[i],small));
                y=pad+(o.temp?mainH+gap:0)+i*(line+gap)+line/2;
            }else{
                float col=columns[i/2];
                x=left+(col-width(extras[i],small))/2;
                boolean second=i%2==1;
                y=blockH/2+(second?1:i+1==count?0:-1)*(line+gap)/2;
                if(second)left+=col+spacing;
            }
            label(c,extras[i],x,y,small,o.mode==2?heat:base);
        }
    }
}
