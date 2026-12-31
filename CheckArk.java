package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class CheckArk {
    public static void main(String[] args)throws Exception{
        if(args.length!=3)throw new IllegalArgumentException("CheckArk index|extract|install source destination");
        File source=new File(args[1]),dest=new File(args[2]);
        if(dest.exists())throw new IOException("Choose a new destination");
        if(args[0].equals("index")){
            BitSet used=new BitSet();
            ArkDisk scan=new ArkDisk(s->{},used);
            scan.extract(source,new File("root"));
            System.out.println(scan.files+" entries, "+used.cardinality()*(long)ArkDisk.CHUNK+" bytes");
            Files.write(dest.toPath(),used.toByteArray(),StandardOpenOption.CREATE_NEW);
        }else if(args[0].equals("extract"))new ArkDisk(System.out::println,null).extract(source,dest);
        else if(args[0].equals("install")){
            if(!dest.mkdir())throw new IOException("Cannot create staging folder");
            try(InputStream in=new FileInputStream(source)){
                new ArkDisk(System.out::println,null).install(in,dest,BitSet.valueOf(Files.readAllBytes(Paths.get("ark.idx"))));
            }
        }else throw new IllegalArgumentException("Unknown action");
    }
}
