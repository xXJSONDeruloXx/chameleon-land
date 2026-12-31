package io.github.jsonderulo.chameleonland;
import java.io.*;

public class CheckRock {
    public static void main(String[] args)throws Exception{
        if(args.length<2||args.length>3||args.length==3&&!args[2].equals("knulli"))
            throw new IllegalArgumentException("CheckRock file.img.gz output [knulli]");
        try(InputStream in=new FileInputStream(args[0])){
            RockDisk.extract(in,new File(args[1]),System.out::println,args.length==3&&args[2].equals("knulli"));
        }
    }
}
