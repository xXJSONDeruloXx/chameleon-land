package io.github.jsonderulo.chameleonland;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.function.Consumer;
import java.util.zip.*;

final class Overlay {
    static final String[][] LIBRARIES={
        {"gb","Nintendo Game Boy","Game Boy (GB)","GB","gambatte"},
        {"gbc","Nintendo Game Boy Color","Game Boy Color (GBC)","GBC","gambatte"},
        {"gba","Nintendo Game Boy Advance","Game Boy Advance (GBA)","GBA","gpsp"},
        {"nes","Nintendo Entertainment System","Nintendo Entertainment System (FC)","FC","fceumm"},
        {"sfc|smc","Super Nintendo Entertainment System","Super Nintendo Entertainment System (SFC)","SFC","snes9x2005_plus"},
        {"md|gen","Sega Genesis","Sega Genesis (MD)","MD","picodrive"},
        {"chd|pbp","Sony PlayStation","Sony PlayStation (PS)","PS","pcsx_rearmed"}
    };
    static String[] library(String name)throws IOException{
        int dot=name.lastIndexOf('.');
        if(dot>0)for(String[] system:LIBRARIES)if(name.substring(dot+1).matches(system[0]))return system;
        throw new IOException("Choose GB, GBC, GBA, NES, SFC, SMC, MD, GEN, PlayStation CHD or PBP");
    }
    static final String MINI="TrimUI Smart Pro",NEXT="RG35XX-H / NextUI";
    static final String FLIP="Miyoo Flip",RGB="Powkiddy RGB30",SPRUCE="Miyoo Flip / spruceOS";
    static final String ROCK="RK3566 Generic / ROCKNIX";
    static String romPath(String model,String[] lib){
        if(ROCK.equals(model))return new String[]{"gb","gbc","gba","nes","snes","megadrive","psx"}[Arrays.asList(LIBRARIES).indexOf(lib)];
        return "Roms/"+(SPRUCE.equals(model)?lib[3]:lib[2]);
    }
    static String platform(String model){
        if(ROCK.equals(model))return "rocknix";
        if(SPRUCE.equals(model))return "spruce";
        return MINI.equals(model)?"tg5040":NEXT.equals(model)?"h700":FLIP.equals(model)?"my355":RGB.equals(model)?"rgb30":"";
    }
    static String medium(String model){
        if(ROCK.equals(model))return "storage/roms";
        return RGB.equals(model)?"storage/roms":NEXT.equals(model)?"mnt/sdcard":supported(model)?"mnt/SDCARD":"mnt/mmc";
    }
    static String chip(String model){
        if(ROCK.equals(model))return "Rockchip RK3566";
        return MINI.equals(model)?"Allwinner A133P":FLIP.equals(model)||SPRUCE.equals(model)||RGB.equals(model)?"Rockchip RK3566":"Allwinner H700";
    }
    static boolean supported(String model){return !platform(model).isEmpty();}
    static String title(String model){return ROCK.equals(model)?"ROCKNIX":SPRUCE.equals(model)?"spruceOS":NEXT.equals(model)?"NextUI":supported(model)?"MinUI":"Supernova";}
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
    static void install(android.content.Context context,InputStream source,File slot,String model,File base,Consumer<String> status)throws Exception{
        if(ROCK.equals(model)){
            if(slot.getUsableSpace()<3200000000L)throw new IOException("Allow 3.2 GB free");
            File payload=new File(slot,"SYSTEM"),root=new File(slot,"root");
            RockDisk.extract(source,payload,status);
            if(!root.mkdir())throw new IOException("Could not prepare system card");
            status.accept("Extracting ROCKNIX programs and themes");
            String lib=context.getApplicationInfo().nativeLibraryDir+"/";
            ProcessBuilder pb=new ProcessBuilder(lib+"libproot.so","-r",base.getPath(),"-w","/","-b","/proc","-b","/dev/null","-b","/dev/urandom",
                "-b",payload.getPath()+":/SYSTEM","-b",root.getPath()+":/unpacked",
                "/usr/bin/unsquashfs","-no-xattrs","-no-progress","-processors","2","-d","/unpacked","/SYSTEM",
                "bin","lib","etc","usr/lib/*.so*","usr/lib/dri","usr/lib/gconv","usr/lib/pulseaudio","usr/share/glvnd","usr/share/drirc.d","usr/share/themes",
                "usr/share/fonts","usr/share/fontconfig","usr/share/retroarch-assets","usr/config/emulationstation","usr/config/retroarch",
                "usr/bin/*.sh","usr/bin/es_*","usr/bin/emulationstation","usr/bin/retroarch");
            for(String tool:"bash sh busybox cat mkdir ln ls chmod grep cp rm awk sed dirname basename touch env find tr cut head tail sort sync".split(" "))pb.command().add("usr/bin/"+tool);
            for(String core:"gambatte mgba fceumm snes9x genesis_plus_gx pcsx_rearmed".split(" "))pb.command().add("usr/lib/libretro/"+core+"_libretro.*");
            Map<String,String> env=pb.environment();env.clear();
            env.put("PROOT_LOADER",lib+"libproot-loader.so");env.put("PROOT_TMP_DIR",context.getCacheDir().getPath());
            env.put("PATH","/bin:/usr/bin");env.put("HOME","/root");env.put("LANG","C.UTF-8");
            Process unpack=pb.directory(slot).redirectErrorStream(true).start();
            String last="";
            try(BufferedReader in=new BufferedReader(new InputStreamReader(unpack.getInputStream()))){
                for(String line;(line=in.readLine())!=null;)if(!line.isEmpty())last=line;
            }
            int result=unpack.waitFor();
            if(result!=0&&result!=2)throw new IOException("Extraction failed ("+result+") "+last);
            for(String part:new String[]{"usr/bin/bash","usr/bin/emulationstation","usr/bin/retroarch","usr/lib/libretro/gambatte_libretro.so","usr/lib/ld-linux-aarch64.so.1"})
                if(!Shelf.regular(new File(root,part)))throw new IOException("Missing "+part+" "+last);
            for(String p:"dev/shm dev/input root sys tmp run proc mnt var/log storage/roms/saves storage/roms/savestates storage/.config storage/.cache".split(" "))new File(root,p).mkdirs();
            for(String[] dirs:LIBRARIES)new File(root,medium(model)+"/"+romPath(model,dirs)).mkdirs();
            Files.delete(payload.toPath());
            new File(slot,"overlay").createNewFile();
            return;
        }
        boolean spruce=SPRUCE.equals(model);
        if(slot.getUsableSpace()<(spruce?4100000000L:1300000000L))throw new IOException(spruce?"Allow 4.1 GB free":"Allow 1.3 GB free");
        boolean next=model.equals(NEXT);
        String digest=next?"d660d064a800bb7019b3f1f0c9d7254fdc33e92cf478e6cc9b480d6788be8f2e":"b1a5ffefb7599ea0f68bddd66ebc8158ee5bb371dfa1990c6fed07117b131632";
        if(spruce)digest="9100e087b74e3de51fea6383121990ce5b831886c12a3ce811497fa3dfc61832";
        File zip=new File(slot,spruce?"release.7z":"release.zip");
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(OutputStream out=new DigestOutputStream(new FileOutputStream(zip),hash)){
            byte[] buf=new byte[65536];int n;long total=0;
            while((n=source.read(buf))!=-1){
                if((total+=n)>(spruce?1701554846L:150000000L))throw new IOException("Unexpected archive size");
                if(spruce&&total%(32<<20)<n)status.accept("Verifying spruceOS  "+total*100/1701554846L+"%");
                out.write(buf,0,n);
            }
        }
        StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
        if(!hex.toString().equals(digest))throw new IOException(spruce?"Choose spruceV4.7.0.7z from Firmware":"Choose the original "+title(model)+" base ZIP linked in Firmware");
        status.accept("Preparing ARM64 runtime");
        File root=new File(slot,"root");
        for(String p:new String[]{"bin","lib","lib64","usr/bin","usr/lib","usr/share/zoneinfo"})cloneTree(new File(base,p),new File(root,p));
        for(String p:new String[]{"dev/shm","dev/input","etc","root","sys","tmp","run","proc","mnt","mnt/sdcard"})new File(root,p).mkdirs();
        status.accept("Installing "+title(model));
        File card=new File(root,medium(model));card.mkdirs();
        if(spruce){
            String lib=context.getApplicationInfo().nativeLibraryDir+"/";
            ProcessBuilder pb=new ProcessBuilder(lib+"libproot.so","-r",root.getPath(),"-w","/mnt/SDCARD","-b","/proc","-b","/dev/null","-b","/dev/urandom","-b",zip.getPath()+":/release.7z",
                "/usr/bin/7zz","x","-y","-bsp1","-bso0","/release.7z","App/PyUI","Themes","Roms","Saves","BIOS",
                "spruce/flip/bin","spruce/flip/lib","spruce/scripts","spruce/bin64","spruce/etc","spruce/flags","spruce/imgs",
                "spruce/Font Files","spruce/zoneinfo","spruce/spruce","RetroArch/ra64.universal","RetroArch/platform",
                "RetroArch/spruce-cheats.cfg","RetroArch/.retroarch/*.cfg");
            for(String[] libInfo:LIBRARIES)pb.command().add("Emu/"+libInfo[3]);
            for(String core:new String[]{"gambatte","mgba","fceumm","picodrive","snes9x","pcsx_rearmed"})
                pb.command().add("RetroArch/.retroarch/cores64/"+core+"_libretro.so");
            Map<String,String> env=pb.environment();env.clear();
            env.put("PROOT_LOADER",lib+"libproot-loader.so");env.put("PROOT_TMP_DIR",context.getCacheDir().getPath());
            env.put("PATH","/bin:/usr/bin");env.put("HOME","/root");env.put("LANG","C.UTF-8");
            Process unpack=pb.directory(slot).redirectErrorStream(true).start();
            StringBuilder log=new StringBuilder();
            java.util.regex.Pattern progress=java.util.regex.Pattern.compile("([0-9]{1,3})%");
            try(Reader r=new InputStreamReader(unpack.getInputStream())){
                char[] b=new char[1024];int n,percent=-1;
                while((n=r.read(b))!=-1){
                    log.append(b,0,n);
                    if(log.length()>2048)log.delete(0,log.length()-2048);
                    java.util.regex.Matcher m=progress.matcher(log);
                    while(m.find())if(Integer.parseInt(m.group(1))>percent){
                        percent=Integer.parseInt(m.group(1));status.accept("Unpacking spruceOS  "+percent+"%");
                    }
                }
                if(unpack.waitFor()!=0)throw new IOException("7-Zip failed. "+log);
            }finally{if(unpack.isAlive())unpack.destroyForcibly();}
            for(String part:new String[]{"App/PyUI/main-ui/mainui.py","spruce/flip/bin/python3.10","spruce/scripts/principal.sh",
                    "RetroArch/ra64.universal","RetroArch/.retroarch/cores64/gambatte_libretro.so","RetroArch/spruce-cheats.cfg"})
                if(!Shelf.regular(new File(card,part)))throw new IOException("Incomplete spruceOS archive: "+part);
            for(String part:new String[]{"App/PyUI","spruce/scripts","spruce/bin64","spruce/flip/bin","RetroArch/ra64.universal"})executable(new File(card,part));
            zip.delete();new File(slot,"overlay").createNewFile();return;
        }
        extract(zip,card,"",true);
        File inner=new File(card,"MinUI.zip");
        extract(inner,card,platform(model),false);
        inner.delete();zip.delete();
        new File(slot,"overlay").createNewFile();
    }
    static void executable(File file){
        if(Shelf.folder(file))for(File item:Objects.requireNonNull(file.listFiles()))executable(item);
        else if(Shelf.regular(file))file.setExecutable(true,true);
    }
}
