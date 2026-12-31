package io.github.jsonderulo.chameleonland;
import java.io.*;

public class CheckRock {
    public static void main(String[] args)throws Exception{
        try(InputStream in=new FileInputStream(args[0])){
            RockDisk.extract(in,new File(args[1]),System.out::println);
        }
    }
}
