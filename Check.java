package io.github.jsonderulo.chameleonland;
import java.io.*;
public class Check {
    public static void main(String[] args)throws Exception{
        if(args.length==3&&args[2].equals("index")){
            ToolsDisk.buildIndex(new File(args[0]),new File(args[1]));return;
        }
        try(FileInputStream source=new FileInputStream(args[0])){
            if(args.length==3&&args[2].equals("tools"))new ToolsDisk(new File(args[1]),System.out::println,null).install(source,new File(args[1]),java.util.BitSet.valueOf(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("tools.idx"))));
            else new Card(System.out::println).install(source,new File(args[1]));
        }
    }
}
