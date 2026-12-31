package io.github.jsonderulo.chameleonland;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;

public final class CheckImages {
    interface Attempt {void run()throws Exception;}
    static void reject(File dir,Attempt action)throws Exception{
        try{
            action.run();
            throw new AssertionError("Incorrect image accepted");
        }catch(IOException expected){
            if(Objects.requireNonNull(dir.list()).length!=0)throw new AssertionError("Partial card left behind",expected);
        }
    }
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory("flash-tests").toFile();
        File output=new File(dir,"SYSTEM");
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(GZIPOutputStream gzip=new GZIPOutputStream(bytes)){gzip.write(new byte[90000]);}
            for(RockDisk.Layout layout:RockDisk.Layout.values()){
                for(byte[] sample:new byte[][]{new byte[0],Arrays.copyOf(bytes.toByteArray(),13),bytes.toByteArray()})
                    reject(dir,()->RockDisk.extract(new ByteArrayInputStream(sample),output,s->{},layout));
            }
            reject(dir,()->new ArkDisk(s->{},null).install(new ByteArrayInputStream(bytes.toByteArray()),dir,new BitSet()));
            if(args.length!=0){
                try(InputStream bat=Files.newInputStream(Paths.get(args[0]))){
                    reject(dir,()->RockDisk.extract(bat,output,s->{},RockDisk.Layout.ROCK));
                }
                try(BufferedInputStream bat=new BufferedInputStream(Files.newInputStream(Paths.get(args[0])))){
                    byte[] header=new byte[10];
                    new DataInputStream(bat).readFully(header);
                    header[4]^=1;
                    InputStream changed=new SequenceInputStream(new ByteArrayInputStream(header),bat);
                    boolean[] verified={false};
                    reject(dir,()->RockDisk.extract(changed,output,s->{if(s.startsWith("Verifying"))verified[0]=true;},RockDisk.Layout.BAT44));
                    if(!verified[0])throw new AssertionError("Did not reach final image verification");
                }
            }
            System.out.println("Invalid images rejected and temporary files removed");
        }finally{Files.delete(dir.toPath());}
    }
}
