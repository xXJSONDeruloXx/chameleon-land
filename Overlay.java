package io.github.jsonderulo.chameleonland;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.function.Consumer;
import java.util.zip.*;

final class Overlay {
    static final String MINI="TrimUI Smart Pro",NEXT="RG35XX-H / NextUI";
    static boolean supported(String model){return MINI.equals(model)||NEXT.equals(model);}
    static String title(String model){return MINI.equals(model)?"MinUI":NEXT.equals(model)?"NextUI":"Supernova";}
    static void cloneTree(File from,File to)throws IOException{
        if(Files.isSymbolicLink(from.toPath())){
            Files.createSymbolicLink(to.toPath(),Files.readSymbolicLink(from.toPath()));
        }else if(Shelf.folder(from)){
            to.mkdirs();
            for(File child:Objects.requireNonNull(from.listFiles()))cloneTree(child,new File(to,child.getName()));
        }else if(Shelf.regular(from)){
            Files.copy(from.toPath(),to.toPath());if(from.canExecute())to.setExecutable(true,true);
        }
    }
    static void extract(File zip,File card,String platform,boolean outer)throws IOException{
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))){
            ZipEntry e;
            while((e=z.getNextEntry())!=null){
                String path=e.getName();
                if(!outer&&!path.startsWith(".system/"+platform+"/")&&!path.startsWith(".system/res/")&&!path.startsWith(".system/common/"))continue;
                if(path.startsWith("/")||path.contains("../"))throw new IOException("Invalid card path");
                File target=new File(card,path);
                if(e.isDirectory()){target.mkdirs();continue;}
                target.getParentFile().mkdirs();
                try(OutputStream out=new FileOutputStream(target)){Shelf.copy(z,out);}
                target.setExecutable(true,true);
            }
        }
    }
    static void install(InputStream source,File slot,String model,File base,Consumer<String> status)throws Exception{
        if(slot.getUsableSpace()<1300000000L)throw new IOException("Allow 1.3 GB free");
        boolean next=model.equals(NEXT);
        String digest=next?"d660d064a800bb7019b3f1f0c9d7254fdc33e92cf478e6cc9b480d6788be8f2e":"b1a5ffefb7599ea0f68bddd66ebc8158ee5bb371dfa1990c6fed07117b131632";
        File zip=new File(slot,"release.zip");
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(OutputStream out=new DigestOutputStream(new FileOutputStream(zip),hash)){
            byte[] buf=new byte[65536];int n,total=0;
            while((n=source.read(buf))!=-1){if((total+=n)>150000000)throw new IOException("Expected base ZIP");out.write(buf,0,n);}
        }
        StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
        if(!hex.toString().equals(digest))throw new IOException("Choose the original "+title(model)+" base ZIP linked in Firmware");
        status.accept("Preparing ARM64 runtime");
        File root=new File(slot,"root");
        for(String p:new String[]{"bin","lib","lib64","usr/bin","usr/lib","usr/share/zoneinfo"})cloneTree(new File(base,p),new File(root,p));
        for(String p:new String[]{"dev/shm","dev/input","etc","root","sys","tmp","run","proc","mnt","mnt/sdcard"})new File(root,p).mkdirs();
        status.accept("Installing "+title(model));
        File card=new File(root,next?"mnt/sdcard":"mnt/SDCARD");card.mkdirs();
        extract(zip,card,"",true);
        File inner=new File(card,"MinUI.zip");
        extract(inner,card,next?"h700":"tg5040",false);
        inner.delete();zip.delete();
        new File(slot,"overlay").createNewFile();
    }
}
