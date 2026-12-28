package org.example.carlinkit.monitor;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

final class Journal {
    static final int LIMIT=128*1024;
    static final String HEADER="время_unix_мс;зона;тысячные_C;ЦП_проц;ОЗУ_проц;доступно_МиБ;статус\n";
    final File current,previous;
    private long until;
    Journal(File dir){
        current=new File(dir,"current.csv");
        previous=new File(dir,"previous.csv");
    }
    synchronized void enable(long now,int minutes){until=minutes==0?0:now+minutes*60000L;}
    synchronized boolean active(long now){return now<until;}
    synchronized void write(long now,String row) throws IOException {
        if(!active(now))return;
        byte[] line=(row+"\n").getBytes(StandardCharsets.UTF_8);
        if(line.length>LIMIT-256)throw new IOException();
        if(current.length()+line.length>LIMIT){
            Files.deleteIfExists(previous.toPath());
            Files.move(current.toPath(),previous.toPath());
        }
        try(FileOutputStream file=new FileOutputStream(current,true)){
            if(current.length()==0)file.write(HEADER.getBytes(StandardCharsets.UTF_8));
            file.write(line);
        }
    }
    synchronized void clear() throws IOException {
        until=0;
        Files.deleteIfExists(previous.toPath());Files.deleteIfExists(current.toPath());
    }
    synchronized void export(OutputStream out)throws IOException{
        out.write(HEADER.getBytes(StandardCharsets.UTF_8));
        for(File f:new File[]{previous,current})if(f.exists()){
            try(BufferedReader r=Files.newBufferedReader(f.toPath())){
                r.readLine();
                for(String s;(s=r.readLine())!=null;)out.write((s+"\n").getBytes(StandardCharsets.UTF_8));
            }
        }
    }
}
