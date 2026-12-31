package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class CheckOnion {
    static void check(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("onion-list").toFile();
        try{
            File card=new File(root,"sd1"),games=new File(root,"sd2");
            File gb=new File(card,"Roms/GB"),shared=new File(games,"ROMS/Nintendo Game Boy");
            check(gb.mkdirs()&&shared.mkdirs());
            Path list=new File(card,"Roms/recentlist.json").toPath();
            for(String name:new String[]{"a.gb","b1.gb","c12.gb","d123.GB","not-a-game.txt","$unsafe.gb"})
                Files.createFile(new File(gb,name).toPath());
            Onion.index(card,null);
            List<String> lines=Files.readAllLines(list);
            check(lines.size()==4);
            for(String row:lines){
                String path=row.split("\"rompath\":\"")[1].split("\"")[0];
                check(path.length()%4==0&&new File(card,path.substring(Onion.SD.length()+1)).isFile());
            }
            Collections.reverse(lines);
            Files.write(list,lines);
            Onion.index(card,null);
            check(Files.readAllLines(list).equals(lines));
            for(int i=0;i<105;i++)Files.createFile(new File(shared,"Shared "+i+".gb").toPath());
            Onion.index(card,games);
            lines=Files.readAllLines(list);
            check(lines.size()==100&&lines.stream().allMatch(row->row.contains("Shared ")));
            Onion.index(card,null);
            check(Files.readAllLines(list).size()==4);
            System.out.println("Onion path alignment, ordering, filtering, card swap and 100-entry limit passed");
        }finally{Card.cleanup(root);}
    }
}
