package io.github.jsonderulo.chameleonland;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;

public class Player extends Activity {
    static WeakReference<Player> active=new WeakReference<>(null);
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final Handler main=new Handler(Looper.getMainLooper());
    volatile java.lang.Process guest;
    MappedByteBuffer bus;
    ImageView panel;
    TextView status;
    Bitmap image;
    volatile boolean suspended,background,dialog,closed;
    static final int AUDIO=4096+1920*1080*4;
    int held,axes,last;
    Shelf shelf;
    String card,unit;
    File home,games;
    String system,media;
    TouchPad pad;
    File local(String name){return new File(home,name);}
    void message(String text){
        main.post(()->{status.setText(text);status.setVisibility(View.VISIBLE);});
    }
    void toast(String text){main.post(()->Toast.makeText(this,text,Toast.LENGTH_LONG).show());}
    void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        shelf=new Shelf(this);
        card=getIntent().getStringExtra("card");
        if(card==null)card=shelf.current();
        if(card.isEmpty()||shelf.model(card).isEmpty()){finish();return;}
        home=shelf.dir(card);
        unit=shelf.machine(card);
        setRequestedOrientation(shelf.orientation(unit));
        system=shelf.model(card);
        media=Overlay.medium(system);
        String data=shelf.game(card);
        if(!data.isEmpty())games=shelf.dir(data);
        active=new WeakReference<>(this);
        FrameLayout screen=new FrameLayout(this);
        screen.setBackgroundColor(0xff101516);
        panel=new ImageView(this);panel.setScaleType(ImageView.ScaleType.FIT_CENTER);
        screen.addView(panel,-1,-1);
        status=new TextView(this);status.setGravity(Gravity.CENTER);status.setTextSize(20);status.setTextColor(0xffffd258);
        screen.addView(status,-1,-1);
        pad=new TouchPad(this);screen.addView(pad,-1,-1);
        screen.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->position());
        panel.setOnTouchListener(this::touch);
        shelf.display(this,screen,unit);immersive();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("instance","Session controls",NotificationManager.IMPORTANCE_LOW));
        if(local("root").isDirectory()){
            Intent initial=registerReceiver(powerStatus,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            listening=true;
            worker.execute(()->{publishBattery(initial);boot();});
        }
        else finish();
    }
    void position(){
        boolean visible=shelf.pref.getBoolean(unit+".pad",false);
        pad.setVisibility(visible?View.VISIBLE:View.GONE);
        View parent=(View)panel.getParent();
        int w=parent.getWidth(),h=parent.getHeight();
        if(w>0&&h>0)pad.layoutButtons(w,h);
        int bottom=visible&&h>w?Math.min((int)(h*.49f),(int)(pad.r*14)):0;
        int x=0,y=0;
        if(shelf.pref.contains(unit+".screen")){
            String[] size=shelf.pref.getString(unit+".screen","640 × 480").split(" × ");
            float aspect=Float.parseFloat(size[0])/Float.parseFloat(size[1]);
            x=Math.max(0,(w-Math.round((h-bottom)*aspect))/2);
            y=Math.max(0,(h-bottom-Math.round(w/aspect))/2);
        }
        panel.setPadding(x,y,x,y+bottom);
    }
    void pick(int code){
        startActivityForResult(Shelf.gamePicker(),code);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null)return;
        worker.execute(()->{
            try{
                String report=shelf.importGames(data,home,games,system);
                toast(Overlay.ONION.equals(system)?report+" • Power on again to refresh GameSwitcher":report);
            }catch(Exception e){toast(e.getMessage());}
        });
    }
    boolean listening;
    final BroadcastReceiver powerStatus=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(!closed&&!isInitialStickyBroadcast())worker.execute(()->publishBattery(intent));
        }
    };
    void publishBattery(Intent status){
        BatteryManager battery=getSystemService(BatteryManager.class);
        int level=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        if(level<0||level>100)return;
        String charging=battery.isCharging()?"1":"0";
        int mv=status==null?0:status.getIntExtra(BatteryManager.EXTRA_VOLTAGE,0);
        try{
            for(String path:new String[]{"axp2202-battery","battery"}){
                String dir="sys/class/power_supply/"+path;
                batteryFile(dir,"capacity",String.valueOf(level));
                batteryFile(dir,"status",charging.equals("1")?"Charging":"Discharging");
                if(mv>0)batteryFile(dir,"voltage_now",String.valueOf(mv*1000L));
            }
            if(!Overlay.supported(system)){
                batteryFile("run/muos/battery","capacity",String.valueOf(level));
                batteryFile("run/muos/battery","charging",charging);
                if(mv>0)batteryFile("run/muos/battery","voltage",String.valueOf(mv));
            }
            batteryFile("sys/class/power_supply/axp2202-usb","online",charging);
            if(Overlay.mini(system))batteryFile("sys/class/gpio/gpio59","value",charging);
            if(Overlay.ONION.equals(system))batteryFile("tmp","percBat",String.valueOf(level));
        }catch(IOException e){android.util.Log.w("Chameleon","Battery update failed",e);}
    }
    void batteryFile(String path,String key,String value)throws IOException{
        File dir=local("root/"+path);
        dir.mkdirs();
        File temp=File.createTempFile("power-",".tmp",dir);
        try{
            Files.write(temp.toPath(),(value+"\n").getBytes());
            Files.move(temp.toPath(),new File(dir,key).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{temp.delete();}
    }
    void bindA30Core(ProcessBuilder pb,String core)throws IOException{
        String path="/mnt/SDCARD/.system/my282/cores/"+core+"_libretro.so";
        File source=local("root"+path);
        if(!Shelf.regular(source))return;
        byte[] bytes=Files.readAllBytes(source.toPath());
        ByteBuffer elf=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        // These ARM32 objects request an executable stack. Android requires a non-executable stack.
        if(bytes.length<52||elf.getInt(0)!=0x464c457f||elf.get(4)!=1||elf.getShort(18)!=40||elf.getShort(42)!=32)return;
        int start=elf.getInt(28),count=Short.toUnsignedInt(elf.getShort(44));
        if(start<52||start>bytes.length-count*32)return;
        for(int i=start;i<start+count*32;i+=32){
            if(elf.getInt(i)!=0x6474e551||elf.getInt(i+24)!=7)continue;
            elf.putInt(i+24,6);
            File copy=local("root/run/"+core+".so");
            Files.deleteIfExists(copy.toPath());
            Files.write(copy.toPath(),bytes,StandardOpenOption.CREATE_NEW);
            pb.command().addAll(6,Arrays.asList("-b",copy.getPath()+":"+path));
            return;
        }
    }
    boolean gpuCapable(){
        return new File("/dev/kgsl-3d0").exists();
    }
    void prepareGpu(ProcessBuilder pb)throws IOException{
        if(!gpuCapable()||!shelf.pref.getBoolean(unit+".gpu",true))return;
        boolean arm32=Overlay.needs32(system);
        File loader=local(arm32?"root/usr/lib32/libvulkan.so.1":"root/usr/lib/libvulkan.so.1");
        if(arm32&&!loader.exists())return;
        if(Overlay.station(system)&&Shelf.regular(local("libvulkan.so.1")))loader=local("libvulkan.so.1");
        else if(!loader.exists()||Overlay.needsMesa(system)){
            loader=null;
            for(String id:shelf.list(false)){
                if(Overlay.supported(shelf.model(id)))continue;
                File source=new File(shelf.dir(id),"root/usr/lib/libvulkan.so.1");
                if(source.exists()){loader=source;break;}
            }
        }
        if(loader==null)return;
        File driver=local("root/gpu");
        if(!driver.mkdir()&&!Shelf.folder(driver))return;
        String graphics=arm32?"gpu32":"gpu";
        String[] files=getAssets().list(graphics);
        if(files==null||files.length==0)return;
        for(String name:files)try(InputStream in=getAssets().open(graphics+"/"+name)){
            File dest=new File(driver,name);
            Files.copy(in,dest.toPath(),StandardCopyOption.REPLACE_EXISTING);
            if(name.equals("check"))dest.setExecutable(true,true);
        }
        if(!Overlay.supported(system))try(InputStream in=getAssets().open("sdl3/libSDL3.so.0")){
            Files.copy(in,new File(driver,"libSDL3.so.0").toPath(),StandardCopyOption.REPLACE_EXISTING);
        }
        Files.copy(loader.toPath(),new File(driver,"libvulkan.so.1").toPath(),StandardCopyOption.REPLACE_EXISTING);
        // Flip launch scripts replace LD_LIBRARY_PATH with the board's library directories.
        if(Overlay.SPRUCE.equals(system))pb.command().addAll(6,Arrays.asList("-b",driver.getPath()+":/usr/miyoo/lib"));
        pb.command().addAll(6,Arrays.asList("-b","/dev/kgsl-3d0"));
        pb.environment().put("TRY_GPU","1");
    }
    volatile boolean saving,replaying;
    final List<File> pendingGpu=new ArrayList<>();
    boolean waitForRenderer()throws InterruptedException{
        for(int ticks=0;!closed&&guest.isAlive()&&ticks<200;){
            Iterator<File> it=pendingGpu.iterator();
            while(it.hasNext()){
                File marker=it.next();
                if(!Shelf.regular(marker))continue;
                try(FileInputStream in=new FileInputStream(marker)){
                    int value=in.read();
                    if(value=='F')return false;
                    if(value=='R')it.remove();
                }catch(IOException ignored){}
            }
            if(pendingGpu.isEmpty())return true;
            if(!background&&!suspended&&!dialog)ticks++;
            Thread.sleep(100);
        }
        return false;
    }
    volatile ProcessBuilder checkpoint;
    static boolean portable(String model){
        return Overlay.RGB.equals(model)||Overlay.MINI.equals(model)||Overlay.FLIP.equals(model)||Overlay.NEXT.equals(model);
    }
    static long pageSize(){return android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE);}
    static boolean canSave(String model){
        return (!Overlay.supported(model)||portable(model)||Overlay.needs32(model)||Overlay.SPRUCE.equals(model)||Overlay.station(model))
            &&(pageSize()==4096||(pageSize()==16384&&!Overlay.needs32(model)));
    }
    static String identity(Shelf s,String id){
        String mode=Shelf.regular(new File(s.dir(id),"root/cham-snap/tree"))
            ?"13/"+s.pref.getBoolean(s.machine(id)+".gpu",true)+"/":"12/";
        return (pageSize()==4096?"":pageSize()+"/")+mode+s.game(id)+"/"+s.pref.getBoolean(id+".saves",false);
    }
    static boolean compatible(Shelf s,String id){
        File f=new File(s.dir(id),"root/cham-snap/ready");
        try{return Shelf.regular(f)&&f.length()<256&&new String(Files.readAllBytes(f.toPath())).equals(identity(s,id));}
        catch(IOException e){return false;}
    }
    void reconnectPanel(File state)throws IOException{
        // Static menus may wait for input before redrawing the shared framebuffer.
        File[] dirs=state.listFiles(f->Shelf.folder(f)&&f.getName().endsWith("_files"));
        if(dirs==null)return;
        for(File folder:dirs){
            File[] frames=folder.listFiles(f->Shelf.regular(f)&&f.getName().startsWith("panel_")&&f.length()==bus.capacity());
            if(frames==null||frames.length==0)continue;
            try(RandomAccessFile file=new RandomAccessFile(frames[0],"r")){
                ByteBuffer src=file.getChannel().map(FileChannel.MapMode.READ_ONLY,0,file.length()).order(ByteOrder.LITTLE_ENDIAN);
                int w=src.getInt(20),h=src.getInt(24);
                if(w<=0||h<=0||w>1920||h>1080)continue;
                src.position(4096).limit(4096+4*w*h);
                bus.position(4096);bus.put(src);bus.putInt(20,w);bus.putInt(24,h);bus.putInt(0,1);
                return;
            }
        }
    }
    void prepareDisk(ProcessBuilder pb,boolean restore)throws IOException{
        File dir=local("root/cham-snap");
        if(restore&&!compatible(shelf,card))throw new IOException("Incompatible suspend data");
        if(!restore)Card.cleanup(dir);
        File state=new File(dir,"state"),prior=new File(dir,"previous");
        if(restore&&Shelf.folder(prior)&&!Shelf.regular(new File(state,"complete"))){
            Card.cleanup(state);
            Files.move(prior.toPath(),state.toPath());
        }
        if(restore){
            reconnectPanel(state);
            File[] expected=state.listFiles(f->f.getName().matches("expect-vk-[0-9]+"));
            if(expected==null)throw new IOException("Cannot read checkpoint");
            for(File entry:expected){
                File marker=new File(dir,entry.getName().substring(7));
                Files.deleteIfExists(marker.toPath());
                pendingGpu.add(marker);
            }
            replaying=!pendingGpu.isEmpty();
        }
        state.mkdirs();
        new File(dir,"bin").mkdirs();
        new File(dir,"lib/dmtcp").mkdirs();
        String assets=Overlay.needs32(system)?"suspend32":pageSize()==16384?"suspend16":"suspend";
        for(String asset:getAssets().list(assets)){
            if(asset.startsWith("COPYING"))continue;
            File dest=new File(dir,(asset.endsWith(".so")?"lib/dmtcp/":"bin/")+asset);
            try(InputStream in=getAssets().open(assets+"/"+asset)){
                Files.copy(in,dest.toPath(),StandardCopyOption.REPLACE_EXISTING);
                dest.setExecutable(true,true);
            }
        }
        try(InputStream in=getAssets().open("checkpoint.sh")){
            Files.copy(in,local("root/checkpoint.sh").toPath(),StandardCopyOption.REPLACE_EXISTING);
        }
        boolean tree=!restore||Shelf.regular(new File(dir,"tree"));
        if(tree){
            Files.write(new File(dir,"tree").toPath(),new byte[0]);
            pb.environment().put("CHAM_TREE","1");
            if(Overlay.needs32(system)){
                pb.environment().put("LD_LIBRARY_PATH","/usr/lib32:/lib:/usr/lib");
                pb.command().addAll(6,Arrays.asList("-b",new File(dir,"bin/dash").getPath()+":/bin/sh!"));
            }
            if(portable(system)||Overlay.SPRUCE.equals(system))pb.command().addAll(6,Arrays.asList("-b",local("root/usr/bin/bash").getPath()+":/bin/sh!"));
        }else if(!Overlay.supported(system)){
            File shim=new File(dir,"bin/retroarch");
            Files.write(shim.toPath(),"#!/bin/sh\nexec /bin/sh /checkpoint.sh /usr/bin/retroarch \"$@\"\n".getBytes());
            shim.setExecutable(true,true);
            String script="/opt/muos/script/var/boot.sh";
            File shadow=new File(dir,"boot.sh");
            String src=new String(Files.readAllBytes(local("root"+script).toPath()));
            Files.write(shadow.toPath(),src.replace("\"/opt/muos/frontend/module/$MODULE\" \"$@\"",
                "/bin/sh /checkpoint.sh \"/opt/muos/frontend/module/$MODULE\" \"$@\"").getBytes());
            String pickles="/opt/muos/script/launch/mu-general.sh";
            File adapter=new File(dir,"pickles.sh");
            String mux="/opt/muos/frontend/module/muxretro";
            Files.write(adapter.toPath(),new String(Files.readAllBytes(local("root"+pickles).toPath())).replace(mux,"/bin/sh /checkpoint.sh "+mux).getBytes());
            adapter.setExecutable(true,true);
            pb.command().addAll(6,Arrays.asList("-b",adapter+":"+pickles));
            pb.command().addAll(6,Arrays.asList("-b",shadow+":"+script));
        }else{
            for(String bin:new String[]{"minui.elf","nextui.elf","minarch.elf"}){
                File shim=new File(dir,"bin/"+bin);
                Files.write(shim.toPath(),("#!/bin/sh\nexec /bin/sh /checkpoint.sh \"$SYSTEM_PATH/bin/"+bin+"\" \"$@\"\n").getBytes());
                shim.setExecutable(true,true);
            }
        }
        String root=local("root").getPath();
        pb.command().addAll(6,Arrays.asList("-b",root,"-b",root.replace("/data/user/0/","/data/data/")));
        File token=new File(dir,"session");
        if(!restore)Files.write(token.toPath(),UUID.randomUUID().toString().getBytes());
        pb.environment().put("CHAM_SESSION",new String(Files.readAllBytes(token.toPath())));
        if(restore)pb.environment().put("RESTORE","1");
        ArrayList<String> command=new ArrayList<>(pb.command().subList(1,pb.command().size()-3));
        command.addAll(Arrays.asList("/bin/sh","/checkpoint.sh","save"));
        checkpoint=new ProcessBuilder(command).directory(home).redirectErrorStream(true).redirectOutput(local("suspend.log"));
        checkpoint.environment().clear();
        checkpoint.environment().putAll(pb.environment());
        checkpoint.environment().put("PATH","/bin:/usr/bin");
    }
    // DMTCP v4 records the actual peer count at the checkpoint barrier.
    static boolean completeSession(File[] files)throws IOException{
        byte[] header=new byte[132];
        HashSet<Integer> pids=new HashSet<>();
        for(File image:files){
            try(DataInputStream in=new DataInputStream(new FileInputStream(image))){in.readFully(header);}
            ByteBuffer data=ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            if(!new String(header,0,28).equals("DMTCP_CHECKPOINT_IMAGE_v4.0\n")
                ||data.getInt(128)!=files.length||!pids.add(data.getInt(104)))return false;
        }
        return true;
    }
    void saveDisk(){
        if(saving||replaying||checkpoint==null||closed)return;
        saving=true;
        suspended=false;
        pause();
        toast("Saving session…");
        worker.execute(()->{
            File dir=local("root/cham-snap"),state=new File(dir,"state"),ready=new File(dir,"ready");
            File prior=new File(dir,"previous");
            boolean moved=false;
            try{
                if(dir.getUsableSpace()<512L*1024*1024)throw new IOException("Free 512 MB to suspend");
                if(!Shelf.regular(new File(dir,"port")))throw new IOException("Open a supported menu or game first");
                Card.cleanup(prior);
                Files.move(state.toPath(),prior.toPath());moved=true;
                Files.createDirectory(state.toPath());
                java.lang.Process cmd=checkpoint.start();
                if(!cmd.waitFor(30,TimeUnit.SECONDS)){cmd.destroyForcibly();throw new IOException("Checkpoint timed out");}
                File[] files=state.listFiles(f->f.getName().endsWith(".dmtcp")&&Shelf.regular(f)&&f.length()>4096);
                if(cmd.exitValue()!=0||files==null||files.length==0||!completeSession(files))throw new IOException("Incomplete session. Try saving again.");
                Files.createFile(new File(state,"complete").toPath());
                File tmp=new File(dir,"ready.tmp");
                Files.write(tmp.toPath(),identity(shelf,card).getBytes());
                Files.move(tmp.toPath(),ready.toPath(),StandardCopyOption.ATOMIC_MOVE);
                moved=false;
                main.post(()->{toast("Saved to system card");finish();});
                Card.cleanup(prior);
            }catch(Exception e){
                new File(dir,"freeze").delete();
                if(moved)try{Card.cleanup(state);Files.move(prior.toPath(),state.toPath());}catch(IOException failure){ready.delete();}
                toast(e.getMessage());saving=false;
            }
        });
    }
    void boot(){
        try{
            message("Starting "+Overlay.title(system));
            for(String asset:new String[]{"panel.so","boot.sh","onion.sh","sdl2.so","sdl32.so","miyoo.so","h700.so","mixer.so","rgb30.so","arkpath.so"})try(InputStream p=getAssets().open(asset)){
                Files.copy(p,local("root/"+asset).toPath(),StandardCopyOption.REPLACE_EXISTING);
            }
            try(RandomAccessFile f=new RandomAccessFile(local("root/run/panel"),"rw")){
                f.setLength(0);f.setLength(AUDIO+65536);
                bus=f.getChannel().map(FileChannel.MapMode.READ_WRITE,0,f.length());bus.order(ByteOrder.LITTLE_ENDIAN);
            }
            String lib=getApplicationInfo().nativeLibraryDir+"/";
            File fb=local("root/dev/fb0");
            Files.deleteIfExists(fb.toPath());
            boolean mini=Overlay.mini(system);
            if(Overlay.ONION.equals(system))Onion.index(local("root/"+media),games);
            if(mini){
                try(RandomAccessFile file=new RandomAccessFile(fb,"rw")){file.setLength(640*480*4*3);}
            }else fb.mkdir();
            android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
            android.net.LinkProperties network=cm.getLinkProperties(cm.getActiveNetwork());
            StringBuilder dns=new StringBuilder();
            if(network!=null)for(java.net.InetAddress addr:network.getDnsServers())dns.append("nameserver ").append(addr.getHostAddress()).append("\n");
            Files.write(local("root/tmp/resolv.conf").toPath(),dns.toString().getBytes());
            if(system.equals(Overlay.NEXT))local("root/sys/class/net/wlan0").mkdirs();
            ProcessBuilder pb=new ProcessBuilder(lib+"libsupervise.so",lib+"libproot.so","-r",local("root").getPath(),"-w","/","-b","/proc","-b","/dev/null","-b","/dev/urandom","-b","/dev/zero","/bin/sh","-c",
                "exec /bin/sh /boot.sh");
            if(!Overlay.station(system))pb.command().addAll(6,Arrays.asList("-b",local("root/usr/lib/libSDL2-2.0.so.0.3200.10").getPath()+":/usr/lib/libSDL2-2.0.so.0.2800.5"));
            boolean spruce=system.equals(Overlay.SPRUCE);
            if(spruce){
                Files.write(local("root/run/cpuinfo").toPath(),"CPU part : 0xd05\n".getBytes());
                pb.command().addAll(8,Arrays.asList("-b",local("root/run/cpuinfo").getPath()+":/proc/cpuinfo"));
                pb.command().addAll(6,Arrays.asList("-b",local("root/usr/lib/libSDL2-2.0.so.0.3200.10").getPath()+":/mnt/SDCARD/App/PyUI/dll/libSDL2-2.0.so"));
            }
            if(system.equals(Overlay.A30))
                for(String core:new String[]{"gpsp","picodrive","pcsx_rearmed"})bindA30Core(pb,core);
            if(system.equals(Overlay.NEXT))
                pb.command().addAll(6,Arrays.asList("-b",local("root/usr/lib/libSDL2-2.0.so.0.3200.10").getPath()+":/mnt/sdcard/.system/h700/lib/libSDL2-2.0.so.0"));
            if(games!=null&&Overlay.supported(system)){
                for(String[] dirs:Overlay.LIBRARIES){
                    File libdir=new File(games,"ROMS/"+dirs[1]);libdir.mkdirs();
                    pb.command().addAll(6,Arrays.asList("-b",libdir.getPath()+":/"+media+"/"+Overlay.romPath(system,dirs)));
                }
                if(mini&&shelf.pref.getBoolean(card+".saves",false)){
                    File shared=new File(games,"States/"+Overlay.title(system)+"/CurrentProfile");
                    shared.mkdirs();
                    pb.command().addAll(6,Arrays.asList("-b",shared.getPath()+":/"+media+"/Saves/CurrentProfile"));
                }else if(Overlay.station(system)&&shelf.pref.getBoolean(card+".saves",false)){
                    for(String part:new String[]{"saves","savestates"}){
                        File shared=new File(games,"States/"+Overlay.title(system)+"/"+part);
                        shared.mkdirs();
                        pb.command().addAll(6,Arrays.asList("-b",shared.getPath()+":/"+media+"/"+part));
                    }
                }else if(spruce&&shelf.pref.getBoolean(card+".saves",false)){
                    for(String part:new String[]{"saves","states"}){
                        File shared=new File(games,"States/spruceOS/"+part);
                        shared.mkdirs();
                        pb.command().addAll(6,Arrays.asList("-b",shared.getPath()+":/"+media+"/Saves/"+part));
                    }
                }else if(shelf.pref.getBoolean(card+".saves",false)){
                    File saves=new File(games,"Saves");saves.mkdirs();
                    pb.command().addAll(6,Arrays.asList("-b",saves.getPath()+":/"+media+"/Saves"));
                    for(String[] dirs:Overlay.LIBRARIES){
                        for(String sub:new String[]{dirs[3]+"-"+dirs[4],".minui/"+dirs[3]}){
                            String path="/"+media+"/.userdata/shared/"+sub;
                            File shared=new File(games,"States/"+Overlay.title(system)+"/"+sub);
                            shared.mkdirs();local("root"+path).mkdirs();
                            pb.command().addAll(6,Arrays.asList("-b",shared.getPath()+":"+path));
                        }
                    }
                }
            }else if(games!=null){
                local("root/mnt/mmc/ROMS/Ports").mkdirs();
                new File(games,"ROMS/Ports").mkdirs();
                TreeMap<String,String> bindings=new TreeMap<>();
                bindings.put("/mnt/sdcard",games.getPath());
                bindings.put("/mnt/mmc/ROMS",new File(games,"ROMS").getPath());
                bindings.put("/mnt/mmc/ROMS/Ports",local("root/mnt/mmc/ROMS/Ports").getPath());
                if(shelf.pref.getBoolean(card+".saves",false)){
                    for(String dir:new String[]{"save","pickles"}){
                        local("root/mnt/mmc/MUOS/"+dir).mkdirs();
                        bindings.put("/mnt/mmc/MUOS/"+dir,new File(games,"MUOS/"+dir).getPath());
                    }
                }
                bindings.forEach((dest,src)->pb.command().addAll(6,Arrays.asList("-b",src+":"+dest)));
            }
            Map<String,String> env=pb.environment();
            env.clear();env.put("PROOT_TMP_DIR",getCacheDir().getPath());env.put("PROOT_LOADER",lib+"libproot-loader.so");
            env.put("PATH","/system/bin");env.put("TMPDIR","/tmp");
            env.put("TZ",TimeZone.getDefault().getID());
            if(Overlay.supported(system))env.put("CHAMELEON",Overlay.platform(system));
            if(Overlay.needs32(system)){
                env.put("PROOT_LOADER_32",lib+"libproot-loader32.so");
                env.put(mini?"MINI_INPUT":"A30_INPUT","1");
            }
            if(Overlay.batFamily(system))env.put("LD_LIBRARY_PATH","/compat:/lib:/usr/lib");
            if(Overlay.ARK.equals(system))env.put("LD_LIBRARY_PATH","/compat:/usr/lib/aarch64-linux-gnu:/usr/lib:/usr/local/lib:/usr/lib/aarch64-linux-gnu/pulseaudio");
            if(spruce)env.put("SPRUCE_INPUT","1");
            boolean restore=getIntent().getBooleanExtra("restore",false);
            if(getIntent().getBooleanExtra("discard",false))Card.cleanup(local("root/cham-snap"));
            if(!restore&&Shelf.regular(local("root/cham-snap/ready")))throw new IOException("Resume or discard this session from the workbench");
            if(!restore&&system.equals(Overlay.KNULLI))Card.cleanup(local("root/tmp/cham-snes"));
            boolean disk=canSave(system)&&(restore||shelf.pref.getBoolean(unit+".disk",false));
            if(!disk||!restore||Shelf.regular(local("root/cham-snap/tree")))try{prepareGpu(pb);}catch(IOException e){android.util.Log.w("Card","Using software graphics",e);}
            if(disk)prepareDisk(pb,restore);
            guest=pb.directory(home).redirectErrorStream(true).redirectOutput(local("boot.log")).start();
            if(closed||isDestroyed()){guest.destroy();return;}
            if(replaying){
                message("Restoring graphics…");
                main.post(this::pause);
                if(!waitForRenderer()){
                    if(!closed){
                        toast("Graphics could not resume. The checkpoint is intact. Try Resume again.");
                        main.post(this::finish);
                    }
                    return;
                }
                replaying=false;
            }
            main.post(()->{pause();draw();new Thread(this::audio,"SDL playback").start();});
            if(Overlay.supported(system))main.postDelayed(new Runnable(){
                int remaining=20;
                public void run(){
                    if(closed||isDestroyed()||last!=0||!guest.isAlive())return;
                    if(!background&&!dialog&&!suspended&&--remaining==0){
                        toast("No display after 20 seconds. Stopping "+Overlay.title(system));
                        finish();
                    }else main.postDelayed(this,1000);
                }
            },1000);
        }catch(Exception e){message(e.toString());}
    }
    void audio(){
        android.media.AudioTrack track=null;
        int pos=0,rate=0;
        ByteBuffer data=bus.duplicate();
        try{
            while(!closed&&guest.isAlive()){
                int hz=bus.getInt(28),end=bus.getInt(32);
                if(background||suspended||dialog||hz<8000||hz>192000){
                    pos=end;Thread.sleep(32);continue;
                }
                if(end==pos){Thread.sleep(5);continue;}
                if(end-pos>16384)pos=end-2048;
                if(rate!=hz){
                    if(track!=null)track.release();
                    rate=hz;
                    int size=android.media.AudioTrack.getMinBufferSize(rate,12,2);
                    track=new android.media.AudioTrack(3,rate,12,2,Math.max(8192,size),1);
                    track.play();
                }
                int count=Math.min(end-pos,16384-(pos&16383));
                data.position(AUDIO+4*(pos&16383));
                int wrote=track.write(data,count*4,android.media.AudioTrack.WRITE_BLOCKING);
                if(wrote<0)return;
                pos+=wrote/4;
            }
        }catch(Exception e){android.util.Log.w("Card","Playback",e);}
        finally{if(track!=null)track.release();}
    }
    void draw(){
        if(isDestroyed()||isFinishing())return;
        if(!guest.isAlive()){
            if(Overlay.ONION.equals(system)&&guest.exitValue()==0){finish();return;}
            message(Overlay.title(system)+" exited ("+guest.exitValue()+")   ·   Hold for controls");
            try(BufferedReader log=new BufferedReader(new FileReader(local("boot.log")))){
                for(int i=0;i<12;i++){String line=log.readLine();if(line==null)break;android.util.Log.e("Card",line);}
            }catch(IOException ignored){}
            return;
        }
        int seq=bus.getInt(0),ver=bus.getInt(36),w=bus.getInt(20),h=bus.getInt(24);
        if(!background&&seq!=last&&(ver&1)==0&&w>0&&h>0&&w<=1920&&h<=1080){
            if(image==null||w!=image.getWidth()||h!=image.getHeight()){
                image=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);image.setHasAlpha(false);
            }
            bus.position(4096);image.copyPixelsFromBuffer(bus);
            if(ver==bus.getInt(36)){
                if(last==0){
                    status.setVisibility(View.GONE);
                    if(Build.VERSION.SDK_INT>=33&&!getPreferences(0).getBoolean("asked",false)){
                        getPreferences(0).edit().putBoolean("asked",true).apply();
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},2);
                    }
                }
                last=seq;panel.setImageBitmap(image);
            }
        }
        panel.postOnAnimation(this::draw);
    }
    String rendererStatus(){
        String prefix=checkpoint==null?"":"Disk suspend  ·  ";
        File log=local("root/tmp/gpu.active");
        if(Shelf.regular(log)&&log.length()<512)try{
            String line=new String(Files.readAllBytes(log.toPath())).trim();
            if(line.contains("zink")&&line.startsWith("GL renderer "))return prefix+"Adreno  ·  "+line.split(" ")[2];
        }catch(IOException ignored){}
        return prefix+"Software";
    }
    void controls(){
        if(dialog||guest==null||saving)return;
        dialog=true;pause();
        String toggle=pad.getVisibility()==0?"Hide controls":"Show controls";
        String state=suspended?"Resume":"Pause in memory";
        List<String> actions=new ArrayList<>(Arrays.asList(state,Overlay.supported(system)?"Import ROM":"Import ROM or trusted PortMaster ZIP","Exit to workbench"));
        if(!Overlay.supported(system))Collections.addAll(actions,"Pickles quicksave","Pickles quickload","Exit Pickles");
        int toggleIndex=actions.size();
        actions.add(toggle);
        int diskIndex=actions.size();
        if(checkpoint!=null&&!replaying)actions.add("Suspend to disk and exit");
        AlertDialog menu=new AlertDialog.Builder(this).setTitle(Overlay.title(system)+"  /  "+rendererStatus())
            .setItems(actions.toArray(new String[0]),(d,i)->{
                if(i==diskIndex){saveDisk();return;}
                if(i==toggleIndex){shelf.pref.edit().putBoolean(unit+".pad",pad.getVisibility()!=0).apply();position();return;}
                if(i==0)suspended=!suspended;
                if(i==1)pick(2);
                if(i==2)finish();
                if(i>=3){
                    suspended=false;
                    worker.execute(()->{
                        try{
                            File pipe=local("root/run/muos/pickles/control");
                            FileDescriptor fd=android.system.Os.open(pipe.getPath(),android.system.OsConstants.O_WRONLY|android.system.OsConstants.O_NONBLOCK|android.system.OsConstants.O_NOFOLLOW,0);
                            try{
                                byte[] msg=(new String[]{"quicksave","quickload","quit"}[i-3]+"\n").getBytes();
                                android.system.Os.write(fd,msg,0,msg.length);
                            }finally{android.system.Os.close(fd);}
                        }catch(Exception e){toast("Pickles is not running");}
                    });
                }
            }).create();
        menu.setOnDismissListener(d->{dialog=false;pause();immersive();});menu.show();
    }
    public static class Pause extends BroadcastReceiver{
        public void onReceive(Context c,Intent i){Player p=active.get();if(p!=null){p.suspended=true;p.pause();}}
    }
    PendingIntent launch(String action){
        return PendingIntent.getActivity(this,0,new Intent(this,Player.class).setAction(action).putExtra("card",card).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    void notice(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled()||guest==null)return;
        Notification.Builder b=new Notification.Builder(this,"instance").setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(Overlay.title(system)+"  ·  "+(suspended?"Suspended":background||dialog?"Paused":"Running"))
            .setContentText("Back = Function   •   Hold the screen for controls")
            .setContentIntent(launch("resume")).setOngoing(true).setOnlyAlertOnce(true);
        if(checkpoint!=null&&!saving&&!replaying)b.addAction(0,"Save & exit",launch("disk"));
        if(!suspended&&!saving)b.addAction(0,"Pause",PendingIntent.getBroadcast(this,0,new Intent(this,Pause.class),PendingIntent.FLAG_IMMUTABLE));
        if(suspended||background)b.addAction(0,"Resume",launch("resume"));
        b.addAction(0,"Controls",launch("controls"));
        nm.notify(1,b.build());
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        if("resume".equals(intent.getAction())){suspended=false;pause();}
        if("disk".equals(intent.getAction()))saveDisk();
        if("controls".equals(intent.getAction()))controls();
    }
    @Override public void onRequestPermissionsResult(int r,String[] names,int[] results){
        super.onRequestPermissionsResult(r,names,results);notice();
    }
    void pause(){
        axes=held=0;
        if(bus!=null){bus.putInt(16,0);bus.putInt(8,background||suspended||dialog?1:0);}
        notice();
    }
    @Override public void onStart(){super.onStart();background=false;pause();}
    @Override public void onStop(){background=true;pause();super.onStop();}
    @Override public void onDestroy(){
        closed=true;
        if(listening)unregisterReceiver(powerStatus);
        if(bus!=null)bus.putInt(12,1);
        if(active.get()==this){active.clear();getSystemService(NotificationManager.class).cancel(1);}
        worker.shutdown();super.onDestroy();
    }
    void onionPreview(){
        if(image==null||closed)return;
        Bitmap frame=image.copy(Bitmap.Config.ARGB_8888,false);
        worker.execute(()->{
            try{
                File marker=local("root/tmp/playing");
                if(!Shelf.regular(marker))return;
                String name=new String(Files.readAllBytes(marker.toPath()),java.nio.charset.StandardCharsets.UTF_8).trim();
                if(!name.matches("(GB|GBC|GBA|FC|SFC|MD|PSX)-[A-Za-z0-9 _.()+-]{1,120}"))return;
                File folder=games!=null&&shelf.pref.getBoolean(card+".saves",false)?
                    new File(games,"States/Onion/CurrentProfile/previews"):local("root/"+media+"/Saves/CurrentProfile/previews");
                folder.mkdirs();
                File temp=File.createTempFile("frame-",".tmp",folder);
                try{
                    try(OutputStream out=new FileOutputStream(temp)){
                        if(!frame.compress(Bitmap.CompressFormat.PNG,100,out))return;
                    }
                    Files.move(temp.toPath(),new File(folder,name+".png").toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                }finally{temp.delete();}
            }catch(IOException e){android.util.Log.w("Onion","Could not save preview",e);}
            finally{frame.recycle();}
        });
    }
    void input(int id,boolean down){
        if((id==8||id==0)&&shelf.pref.getBoolean(unit+".swap",false))id=8-id;
        if(bus==null)return;
        if(suspended){if(down)controls();return;}
        if(down&&id==14&&Overlay.ONION.equals(system))onionPreview();
        int bit=1<<id;
        if(down){held|=bit;bus.putInt(16,held|axes);}
        else{
            held&=~bit;
            main.postDelayed(()->bus.putInt(16,held|axes),94);
        }
        if((held&3072)==3072)controls();
    }
    void tap(int id){input(id,true);input(id,false);}
    @Override public void onBackPressed(){if(guest==null)finish();else tap(14);}
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int k=e.getKeyCode();
        int id=k==19?4:k==20?5:k==21?6:k==22?7:k==96||k==23||k==66?8:k==97||k==67?0:k==99?9:k==100?1:k==108?3:k==109?2:k==102?10:k==103?11:k==104?12:k==105?13:k==4||k==110||k==82?14:-1;
        if(id<0||guest==null)return super.dispatchKeyEvent(e);
        if(e.getRepeatCount()==0)input(id,e.getAction()==0);
        return true;
    }
    @Override public boolean onGenericMotionEvent(MotionEvent e){
        if(bus==null||(e.getSource()&InputDevice.SOURCE_CLASS_JOYSTICK)==0)return super.onGenericMotionEvent(e);
        float x=e.getAxisValue(15)+e.getAxisValue(0),y=e.getAxisValue(16)+e.getAxisValue(1);
        axes=(x<-.5?64:x>.5?128:0)|(y<-.5?16:y>.5?32:0);bus.putInt(16,held|axes);return true;
    }
    float tx,ty;
    boolean touch(View v,MotionEvent e){
        if(e.getAction()==0){tx=e.getX();ty=e.getY();}
        if(e.getAction()==1){
            float x=e.getX()-tx,y=e.getY()-ty;
            if(Math.max(Math.abs(x),Math.abs(y))>v.getHeight()*.06)tap(Math.abs(x)>Math.abs(y)?(x>0?6:7):(y>0?4:5));
            else if(e.getEventTime()-e.getDownTime()>450||suspended)controls();
            else tap(tx<v.getWidth()*.2?0:8);
        }
        return true;
    }
}
