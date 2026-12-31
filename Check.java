package io.github.jsonderulo.chameleonland;
import java.io.*;
public class Check {
    public static void main(String[] args)throws Exception{
        try(FileInputStream source=new FileInputStream(args[0])){
            new Card(System.out::println).install(source,new File(args[1]));
        }
    }
}
