package io.github.jsonderulo.chameleonland;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.OpenableColumns;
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
    File local(String name){return new File(getFilesDir(),name);}
    void message(String text){
        main.post(()->{status.setText(text);status.setVisibility(View.VISIBLE);});
    }
    void toast(String text){main.post(()->Toast.makeText(this,text,Toast.LENGTH_LONG).show());}
    void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        active=new WeakReference<>(this);
        FrameLayout screen=new FrameLayout(this);
        screen.setBackgroundColor(0xff101516);
        panel=new ImageView(this);panel.setScaleType(ImageView.ScaleType.FIT_CENTER);
        screen.addView(panel,-1,-1);
        status=new TextView(this);status.setGravity(Gravity.CENTER);status.setTextSize(20);status.setTextColor(0xffffd258);
        screen.addView(status,-1,-1);
        panel.setOnTouchListener(this::touch);
        setContentView(screen);immersive();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("instance","Session controls",NotificationManager.IMPORTANCE_LOW));
        if(local("root").isDirectory())worker.execute(this::boot);
        else welcome();
    }
    void welcome(){
        new AlertDialog.Builder(this).setTitle("chameleon-land")
            .setMessage("Select the original RG35XX-H Supernova Full R2 .img.xz from MustardOS. Allow 8.2 GB of free space during installation. Your source image stays unchanged.\n\nThis runs the card’s ARM64 userspace under Android. Hold the screen for host controls. Back sends Function.")
            .setPositiveButton("Select image",(d,i)->pick(1)).setNegativeButton("Exit",(d,i)->finish())
            .setOnCancelListener(d->finish()).show();
    }
    void pick(int code){
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),code);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null){if(request==1)welcome();return;}
        worker.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(data.getData())){
                if(request==1){
                    message("Checking Supernova image…");
                    File old=local("install");
                    if(old.exists())Card.cleanup(old);
                    new Card(this::message).install(in,getFilesDir());
                    boot();
                }else{
                    String name;
                    try(android.database.Cursor c=getContentResolver().query(data.getData(),new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                        if(c==null||!c.moveToFirst())throw new IOException("No filename");
                        name=c.getString(0).replaceAll("[^A-Za-z0-9 _.()+-]","_");
                    }
                    if(name.startsWith(".")||name.length()>120)throw new IOException("Invalid filename");
                    String lower=name.toLowerCase(Locale.ROOT);
                    if(lower.endsWith(".zip")){
                        File zip=local("pending");
                        try(OutputStream out=new FileOutputStream(zip)){
                            byte[] buf=new byte[65536];int n,total=0;
                            while((n=in.read(buf))!=-1){if((total+=n)>268435456)throw new IOException("ZIP exceeds 256 MiB");out.write(buf,0,n);}
                        }
                        Files.move(zip.toPath(),local("root/mnt/mmc/MUOS/PortMaster/autoinstall/"+name).toPath());
                        toast("Queued. Launch PortMaster from Applications.");return;
                    }
                    String dir=lower.endsWith(".gb")?"Nintendo Game Boy":lower.endsWith(".gbc")?"Nintendo Game Boy Color":null;
                    if(dir==null)throw new IOException("Select a .gb or .gbc file");
                    File folder=local("root/mnt/mmc/ROMS/"+dir);folder.mkdirs();
                    File temp=local("pending");
                    try(OutputStream out=new FileOutputStream(temp)){
                        int n,total=0;byte[] b=new byte[65536];
                        while((n=in.read(b))!=-1){if((total+=n)>8388608)throw new IOException("Too large");out.write(b,0,n);}
                        if(total<32768||total%16384!=0)throw new IOException("Invalid size");
                    }
                    Files.move(temp.toPath(),new File(folder,name).toPath());toast("Imported "+name);
                }
            }catch(Exception e){
                toast(e.toString());android.util.Log.e("Card","Import",e);
                if(request==1)main.post(this::welcome);
            }
        });
    }
    void boot(){
        try{
            message("Starting MustardOS   /   Supernova 2612");
            for(String asset:new String[]{"panel.so","boot.sh","sdl2.so"})try(InputStream p=getAssets().open(asset)){
                Files.copy(p,local("root/"+asset).toPath(),StandardCopyOption.REPLACE_EXISTING);
            }
            try(RandomAccessFile f=new RandomAccessFile(local("root/run/panel"),"rw")){
                f.setLength(0);f.setLength(AUDIO+65536);
                bus=f.getChannel().map(FileChannel.MapMode.READ_WRITE,0,f.length());bus.order(ByteOrder.LITTLE_ENDIAN);
            }
            String lib=getApplicationInfo().nativeLibraryDir+"/";
            File fb=local("root/dev/fb0");
            Files.deleteIfExists(fb.toPath());
            fb.mkdir();
            android.net.ConnectivityManager cm=getSystemService(android.net.ConnectivityManager.class);
            android.net.LinkProperties network=cm.getLinkProperties(cm.getActiveNetwork());
            StringBuilder dns=new StringBuilder();
            if(network!=null)for(java.net.InetAddress addr:network.getDnsServers())dns.append("nameserver ").append(addr.getHostAddress()).append("\n");
            Files.write(local("root/tmp/resolv.conf").toPath(),dns.toString().getBytes());
            ProcessBuilder pb=new ProcessBuilder(lib+"libsupervise.so",lib+"libproot.so","-r",local("root").getPath(),"-w","/","-b","/proc","-b","/dev/null","-b","/dev/urandom","-b","/dev/zero","/bin/sh","-c",
                "exec /bin/sh /boot.sh");
            pb.command().addAll(6,Arrays.asList("-b",local("root/usr/lib/libSDL2-2.0.so.0.3200.10").getPath()+":/usr/lib/libSDL2-2.0.so.0.2800.5"));
            Map<String,String> env=pb.environment();
            env.clear();env.put("PROOT_TMP_DIR",getCacheDir().getPath());env.put("PROOT_LOADER",lib+"libproot-loader.so");
            env.put("PATH","/system/bin");env.put("TMPDIR","/tmp");
            env.put("TZ",TimeZone.getDefault().getID());
            guest=pb.directory(getFilesDir()).redirectErrorStream(true).redirectOutput(local("boot.log")).start();
            if(isDestroyed()){guest.destroy();return;}
            main.post(()->{pause();draw();new Thread(this::audio,"SDL playback").start();});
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
            message("MustardOS exited ("+guest.exitValue()+")   ·   Hold for controls");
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
    void controls(){
        if(dialog||guest==null)return;
        dialog=true;pause();
        AlertDialog menu=new AlertDialog.Builder(this).setTitle("chameleon-land   /   2612")
            .setItems(new String[]{suspended?"Resume":"Suspend","Import ROM or trusted PortMaster ZIP","Exit instance","Pickles quicksave","Pickles quickload","Exit Pickles"},(d,i)->{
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
        return PendingIntent.getActivity(this,0,new Intent(this,Player.class).setAction(action),PendingIntent.FLAG_IMMUTABLE);
    }
    void notice(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled()||guest==null)return;
        Notification.Builder b=new Notification.Builder(this,"instance").setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("MustardOS 2612  ·  "+(suspended?"Suspended":background||dialog?"Paused":"Running"))
            .setContentText("Back = Function   •   Hold the screen for controls")
            .setContentIntent(launch("resume")).setOngoing(true).setOnlyAlertOnce(true);
        if(!suspended)b.addAction(0,"Suspend",PendingIntent.getBroadcast(this,0,new Intent(this,Pause.class),PendingIntent.FLAG_IMMUTABLE));
        b.addAction(0,"Resume",launch("resume")).addAction(0,"Controls",launch("controls"));
        nm.notify(1,b.build());
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        if("resume".equals(intent.getAction())){suspended=false;pause();}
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
        if(bus!=null)bus.putInt(12,1);
        if(active.get()==this){active.clear();getSystemService(NotificationManager.class).cancel(1);}
        worker.shutdown();super.onDestroy();
    }
    void input(int id,boolean down){
        if(bus==null)return;
        if(suspended){if(down)controls();return;}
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
