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
    static final String KNULLI="RG35XX-H / KNULLI";
    static final String BAT="RG35XX-H / Batocera";
    static final String ARK="Powkiddy RGB30 / ArkOS";
    static final String A30="Miyoo A30";
    static final String ALLIUM="Miyoo Mini / Allium";
    static final String ONION="Miyoo Mini / Onion";
    static boolean mini(String model){return ALLIUM.equals(model)||ONION.equals(model);}
    static boolean needs32(String model){return A30.equals(model)||mini(model);}
    static boolean arm32(){return Arrays.asList(android.os.Build.SUPPORTED_32_BIT_ABIS).contains("armeabi-v7a");}
    static boolean batFamily(String model){return BAT.equals(model)||KNULLI.equals(model);}
    static boolean needsMesa(String model){return ARK.equals(model)||batFamily(model);}
    static boolean station(String model){return ROCK.equals(model)||needsMesa(model);}
    static String romPath(String model,String[] lib){
        if(station(model))return new String[]{"gb","gbc","gba","nes","snes","megadrive","psx"}[Arrays.asList(LIBRARIES).indexOf(lib)];
        if(ONION.equals(model)&&lib[3].equals("PS"))return "Roms/PSX";
        return "Roms/"+(SPRUCE.equals(model)||mini(model)?lib[3]:lib[2]);
    }
    static String platform(String model){
        if(ONION.equals(model))return "onion";
        if(ARK.equals(model))return "arkos";
        if(ALLIUM.equals(model))return "allium";
        if(A30.equals(model))return "my282";
        if(BAT.equals(model))return "batocera";
        if(KNULLI.equals(model))return "knulli";
        if(ROCK.equals(model))return "rocknix";
        if(SPRUCE.equals(model))return "spruce";
        return MINI.equals(model)?"tg5040":NEXT.equals(model)?"h700":FLIP.equals(model)?"my355":RGB.equals(model)?"rgb30":"";
    }
    static String medium(String model){
        if(ARK.equals(model))return "roms";
        if(batFamily(model))return "userdata/roms";
        if(ROCK.equals(model))return "storage/roms";
        return RGB.equals(model)?"storage/roms":NEXT.equals(model)?"mnt/sdcard":supported(model)?"mnt/SDCARD":"mnt/mmc";
    }
    static String chip(String model){
        if(mini(model))return "SigmaStar SSD202D";
        if(A30.equals(model))return "Allwinner A33";
        if(ROCK.equals(model)||ARK.equals(model))return "Rockchip RK3566";
        return MINI.equals(model)?"Allwinner A133P":FLIP.equals(model)||SPRUCE.equals(model)||RGB.equals(model)?"Rockchip RK3566":"Allwinner H700";
    }
    static boolean supported(String model){return !platform(model).isEmpty();}
    static String title(String model){return ONION.equals(model)?"Onion":ARK.equals(model)?"ArkOS":BAT.equals(model)?"Batocera":ALLIUM.equals(model)?"Allium":KNULLI.equals(model)?"KNULLI":ROCK.equals(model)?"ROCKNIX":SPRUCE.equals(model)?"spruceOS":NEXT.equals(model)?"NextUI":supported(model)?"MinUI":"Supernova";}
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
        if(station(model)){
            boolean knulli=batFamily(model),ark=ARK.equals(model);
            boolean bat=BAT.equals(model);
            long required=ark?1600000000L:knulli?4000000000L:3200000000L;
            if(slot.getUsableSpace()<required)throw new IOException("Allow "+(required/1e9)+" GB free");
            File mesa=null;
            if(needsMesa(model)){
                mesa=new RuntimeFiles(new Shelf(context)).find(true,false);
                if(mesa==null)throw new IOException("Graphics libraries unavailable. Retry the import.");
            }
            File payload=new File(slot,"SYSTEM"),root=new File(slot,"root");
            if(ark){
                try(InputStream map=context.getAssets().open("ark.idx")){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    Shelf.copy(map,bytes);
                    new ArkDisk(status,null).install(source,slot,BitSet.valueOf(bytes.toByteArray()));
                }
                for(String path:new String[]{"usr/bin/emulationstation/emulationstation","opt/retroarch/bin/retroarch","home/ark/.config/retroarch/cores/gambatte_libretro.so","tempthemes/es-theme-sagabox/theme.xml"})
                    if(!Shelf.regular(new File(root,path)))throw new IOException("Missing "+path);
            }else extractStation(context,source,slot,model,base,status,payload,root,knulli,bat,false);
            if(needsMesa(model)){
                status.accept("Installing the software graphics driver");
                File compat=new File(root,"compat");
                compat.mkdir();
                for(File f:Objects.requireNonNull(new File(mesa,"usr/lib").listFiles())){
                    if(f.getName().matches("lib(EGL.*|GLES.*|GLdispatch|SDL2-2.0|gbm|gallium.*|drm|expat|wayland-client|X.*|xcb.*|xshmfence|stdc[+][+]|gcc_s|zstd|z|c|m|dl|rt|pthread|resolv)[.]so.*"))
                        cloneTree(f,new File(compat,f.getName()));
                }
                Files.createSymbolicLink(new File(compat,ark?"libmali.so.1":"libmali.so.0").toPath(),java.nio.file.Paths.get(ark?"libGLESv1_CM.so.1":"libGLESv2.so.2"));
                String loader="ld-linux-aarch64.so.1";
                File dest=new File(root,(ark?"usr/lib/":"lib/")+loader);
                Files.copy(new File(mesa,"usr/lib/"+loader).toPath(),dest.toPath(),StandardCopyOption.REPLACE_EXISTING);
                dest.setExecutable(true,true);
                for(String path:new String[]{"usr/lib/dri","usr/share/glvnd","usr/share/drirc.d"})cloneTree(new File(mesa,path),new File(root,path));
                new File(root,"storage").mkdirs();
                Files.createSymbolicLink(new File(root,"storage/roms").toPath(),java.nio.file.Paths.get("/"+medium(model)));
            }
            for(String p:"dev/shm dev/input root sys tmp run proc mnt var/log storage/.config storage/.cache".split(" "))new File(root,p).mkdirs();
            for(String p:new String[]{"saves","savestates"})new File(root,medium(model)+"/"+p).mkdirs();
            for(String[] dirs:LIBRARIES)new File(root,medium(model)+"/"+romPath(model,dirs)).mkdirs();
            Files.copy(new File(base,"usr/lib/libvulkan.so.1").toPath(),new File(slot,"libvulkan.so.1").toPath());
            new File(slot,"overlay").createNewFile();
            return;
        }
        installArchive(context,source,slot,model,base,status);
    }
    static void extractStation(android.content.Context context,InputStream source,File slot,String model,File base,Consumer<String> status,File payload,File root,boolean knulli,boolean bat,boolean libraries)throws Exception{
            RockDisk.extract(source,payload,status,BAT.equals(model)?RockDisk.Layout.BAT44:knulli?RockDisk.Layout.GLADIATOR:RockDisk.Layout.ROCK);
            if(!root.mkdir())throw new IOException("Could not prepare system card");
            status.accept("Extracting "+title(model)+" programs and themes");
            String lib=context.getApplicationInfo().nativeLibraryDir+"/";
            ProcessBuilder pb=new ProcessBuilder(lib+"libproot.so","-r",base.getPath(),"-w","/","-b","/proc","-b","/dev/null","-b","/dev/urandom",
                "-b",payload.getPath()+":/SYSTEM","-b",root.getPath()+":/unpacked",
                "/usr/bin/unsquashfs","-no-xattrs","-no-progress","-processors","2","-d","/unpacked","/SYSTEM",
                "bin","lib","etc","usr/lib/*.so*","usr/lib/dri","usr/lib/gconv","usr/lib/pulseaudio","usr/share/glvnd","usr/share/drirc.d","usr/share/themes",
                "usr/share/fonts","usr/share/fontconfig","usr/share/retroarch-assets","usr/config/emulationstation","usr/config/retroarch",
                "usr/bin/*.sh","usr/bin/es_*","usr/bin/emulationstation","usr/bin/retroarch");
            if(knulli)Collections.addAll(pb.command(),"usr/share/espeak-data","usr/share/emulationstation","usr/share/batocera/datainit/system/batocera.conf",
                "usr/share/batocera/datainit/system/configs/emulationstation","usr/share/libretro/assets","usr/share/libretro/info","usr/bin/coreutils","usr/bin/gawk","usr/lib/libretro/genesisplusgx_libretro.so");
            if(bat)pb.command().removeAll(Arrays.asList("usr/lib/dri","usr/share/glvnd","usr/share/drirc.d"));
            if(!knulli&&arm32())pb.command().add("usr/lib32/*.so*");
            for(String tool:"bash sh busybox cat mkdir ln ls chmod grep cp rm awk sed dirname basename touch env find tr cut head tail sort sync".split(" "))pb.command().add("usr/bin/"+tool);
            for(String core:"gambatte mgba fceumm snes9x genesis_plus_gx pcsx_rearmed".split(" "))pb.command().add("usr/lib/libretro/"+core+"_libretro.*");
            if(libraries){
                List<String> cmd=pb.command();
                cmd.subList(cmd.indexOf("/SYSTEM")+1,cmd.size()).clear();
                Collections.addAll(cmd,"usr/lib/*.so*","usr/lib/dri","usr/share/glvnd","usr/share/drirc.d");
                if(arm32())cmd.add("usr/lib32/*.so*");
            }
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
            if(libraries){Files.delete(payload.toPath());return;}
            if(bat){
                status.accept("Installing Batocera cores");
                Files.delete(payload.toPath());
                Files.move(RockDisk.cores(payload).toPath(),payload.toPath());
                List<String> args=pb.command();
                args.subList(args.indexOf("/SYSTEM")+1,args.size()).clear();
                args.add(args.indexOf("-no-xattrs"),"-f");
                for(String core:"gambatte mgba fceumm snes9x genesisplusgx pcsx_rearmed".split(" "))args.add("usr/lib/libretro/"+core+"_libretro.so");
                Process cores=pb.start();
                String failure="";
                try(BufferedReader log=new BufferedReader(new InputStreamReader(cores.getInputStream()))){
                    for(String line;(line=log.readLine())!=null;)if(line.contains("ERROR")||failure.isEmpty())failure=line;
                }
                int code=cores.waitFor();
                if(code!=0&&code!=2)throw new IOException("Batocera cores ("+code+") "+failure);
                for(String core:"gambatte mgba fceumm snes9x genesisplusgx pcsx_rearmed".split(" "))
                    if(!Shelf.regular(new File(root,"usr/lib/libretro/"+core+"_libretro.so")))throw new IOException("Missing "+core+" core. "+failure);
            }
            for(String part:new String[]{knulli?"bin/bash":"usr/bin/bash","usr/bin/emulationstation","usr/bin/retroarch","usr/lib/libretro/gambatte_libretro.so",knulli?"lib/ld-linux-aarch64.so.1":"usr/lib/ld-linux-aarch64.so.1"})
                if(!Shelf.regular(new File(root,part)))throw new IOException("Missing "+part+" "+last);
            Files.delete(payload.toPath());
    }
    static void installArchive(android.content.Context context,InputStream source,File slot,String model,File base,Consumer<String> status)throws Exception{
        boolean spruce=SPRUCE.equals(model);
        boolean allium=mini(model),onion=ONION.equals(model);
        if(slot.getUsableSpace()<(spruce?4100000000L:allium?2200000000L:1300000000L))throw new IOException(spruce?"Allow 4.1 GB free":allium?"Allow 2.2 GB free":"Allow 1.3 GB free");
        boolean next=model.equals(NEXT);
        String digest=next?"d660d064a800bb7019b3f1f0c9d7254fdc33e92cf478e6cc9b480d6788be8f2e":"b1a5ffefb7599ea0f68bddd66ebc8158ee5bb371dfa1990c6fed07117b131632";
        if(spruce)digest="9100e087b74e3de51fea6383121990ce5b831886c12a3ce811497fa3dfc61832";
        if(allium)digest="14b7e3d0969f13837c6a21f05affeb8e12290c19e206a50b7558337260e52996";
        if(onion)digest="4739938e45688ade02d2c8947d4012345916d1ca04ab33f5b2b1949bf8e66166";
        File zip=new File(slot,spruce?"release.7z":"release.zip");
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(OutputStream out=new DigestOutputStream(new FileOutputStream(zip),hash)){
            byte[] buf=new byte[65536];int n;long total=0;
            while((n=source.read(buf))!=-1){
                if((total+=n)>(spruce?1701554846L:onion?431761685L:allium?242288750L:150000000L))throw new IOException("Unexpected archive size");
                if(spruce&&total%(32<<20)<n)status.accept("Verifying spruceOS  "+total*100/1701554846L+"%");
                out.write(buf,0,n);
            }
        }
        StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
        if(!hex.toString().equals(digest))throw new IOException(spruce?"Choose spruceV4.7.0.7z from Firmware":"Choose the original "+title(model)+" base ZIP linked in Firmware");
        status.accept(needs32(model)?"Preparing ARM32 runtime":"Preparing ARM64 runtime");
        File root=new File(slot,"root");
        if(needs32(model)){
            if(!arm32())throw new IOException("This handheld requires native 32-bit ARM support");
            File runtime=new RuntimeFiles(new Shelf(context)).find(true,true);
            if(runtime==null)throw new IOException("ARM32 libraries unavailable. Retry the import.");
            File libs=new File(runtime,"usr/lib32");
            status.accept("Copying ARM32 libraries");
            cloneTree(libs,new File(root,"usr/lib32"));
            executable(new File(root,"usr/lib32"));
        }
        for(String p:new String[]{"bin","lib","lib64","usr/bin","usr/lib","usr/share/zoneinfo"})cloneTree(new File(base,p),new File(root,p));
        for(String p:new String[]{"dev/shm","dev/input","etc","root","sys","tmp","run","proc","mnt","mnt/sdcard"})new File(root,p).mkdirs();
        status.accept("Installing "+title(model));
        File card=new File(root,medium(model));card.mkdirs();
        if(onion){
            Onion.install(context,zip,card,root,status);
            Files.delete(zip.toPath());
            new File(slot,"overlay").createNewFile();
            return;
        }
        if(spruce){
            String lib=context.getApplicationInfo().nativeLibraryDir+"/";
            ProcessBuilder pb=new ProcessBuilder(lib+"libproot.so","-r",root.getPath(),"-w","/mnt/SDCARD","-b","/proc","-b","/dev/null","-b","/dev/urandom","-b",zip.getPath()+":/release.7z",
                "/usr/bin/7zz","x","-y","-bsp1","-bso0","/release.7z","App/PyUI","Themes","Roms","Saves","BIOS",
                "spruce/flip/bin","spruce/flip/lib","spruce/scripts","spruce/bin64","spruce/etc","spruce/flags","spruce/imgs",
                "App/RetroArch","App/PortMaster","spruce/portmaster","Emu/PORTS",
                "spruce/Font Files","spruce/zoneinfo","spruce/spruce","RetroArch/ra64.universal","RetroArch/platform",
                "RetroArch/spruce-cheats.cfg","RetroArch/.retroarch/*.cfg");
            for(String[] libInfo:LIBRARIES)pb.command().add("Emu/"+libInfo[3]);
            for(String core:"gambatte mgba armgba gpsp pokedaisy_gba pokedaisy_gbc fceumm nestopia quicknes armnes picodrive genesis_plus_gx snes9x armsnes chimerasnes mednafen_supafaust pcsx_rearmed".split(" "))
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
            for(String part:new String[]{"App/PyUI","App/RetroArch","App/PortMaster","spruce/scripts","spruce/bin64","spruce/flip/bin","RetroArch/ra64.universal"})executable(new File(card,part));
            zip.delete();new File(slot,"overlay").createNewFile();return;
        }
        extract(zip,card,"",true);
        if(allium){
            if(!Shelf.regular(new File(card,".allium/bin/allium-launcher")))throw new IOException("Missing Allium launcher");
            for(String[] dirs:LIBRARIES)new File(card,romPath(model,dirs)).mkdirs();
            Files.delete(zip.toPath());
            new File(slot,"overlay").createNewFile();
            return;
        }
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
