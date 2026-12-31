package io.github.jsonderulo.chameleonland;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.function.*;

public class Bench extends Activity {
    static final int INK=0xff172526,PAPER=0xfff4f0e6,EDGE=0xffd8d5c9,MINT=0xffa5e7c2,RED=0xfffe784d;
    Shelf shelf;
    String target,selected;
    final ExecutorService work=Executors.newSingleThreadExecutor();
    int page;
    boolean busy;
    String progress="";
    TextView note;
    TextView transfer;
    String transferLine;
    boolean online;
    volatile boolean cancelled;
    boolean committed;
    LinearLayout body;
    boolean landscape;
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout row(boolean horizontal){
        LinearLayout r=new LinearLayout(this);r.setOrientation(horizontal?0:1);r.setGravity(Gravity.CENTER_VERTICAL);return r;
    }
    void put(LinearLayout parent,View view,int w,int h,float weight,int margin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(w,h,weight);
        int m=dp(margin);lp.setMargins(m,m,m,m);parent.addView(view,lp);
    }
    TextView text(String str,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(str);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(5),dp(4),dp(5),dp(4));return t;
    }
    GradientDrawable bg(int color,int stroke){
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(13));d.setColor(color);d.setStroke(dp(1),stroke);return d;
    }
    void action(View v,int color,Runnable fn){
        StateListDrawable state=new StateListDrawable();
        state.addState(new int[]{android.R.attr.state_pressed},bg(RED,INK));
        state.addState(new int[]{android.R.attr.state_focused},bg(color,RED));
        state.addState(new int[]{},bg(color,color==0xffffffff?EDGE:color));
        v.setBackground(state);v.setFocusable(true);v.setClickable(true);v.setOnClickListener(x->fn.run());
        v.setOnFocusChangeListener((view,focus)->{view.setScaleX(focus?.98f:1);view.setScaleY(focus?.98f:1);});
    }
    TextView button(String s,int color,Runnable fn){
        TextView t=text(s,15,color==INK?PAPER:INK,true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));
        t.setPadding(dp(9),dp(5),dp(9),dp(5));action(t,color,fn);return t;
    }
    void entry(LinearLayout p,String title,String caption,int tint,Runnable fn){
        LinearLayout r=row(true);r.setPadding(dp(10),dp(9),dp(11),dp(9));action(r,0xffffffff,fn);
        if(tint!=0)put(r,new Chip(this,tint),dp(44),dp(53),0,2);
        LinearLayout labels=row(false);
        labels.addView(text(title,16,INK,true));labels.addView(text(caption,12,0xff536362,false));
        put(r,labels,0,-2,1,2);r.addView(text("›",24,INK,true));put(p,r,-1,-2,0,4);
    }
    static class Chip extends View{
        int tint;
        Chip(Context c,int tint){super(c);this.tint=tint;}
        protected void onDraw(Canvas c){
            c.scale(getWidth()/44f,getHeight()/53f);
            drawCard(c,new Paint(3),tint);
        }
        static void drawCard(Canvas c,Paint p,int tint){
            Path s=new Path();s.moveTo(3,1);s.lineTo(31,1);s.lineTo(41,11);s.lineTo(41,50);s.lineTo(3,50);s.close();
            p.setColor(INK);c.drawPath(s,p);p.setColor(tint);c.drawRoundRect(5,17,39,47,3,3,p);
            p.setColor(0xffd5b871);for(int i=0;i<6;i++)c.drawRect(7+4*i,4,10+4*i,12,p);
            p.setColor(INK);p.setTextSize(10);p.setFakeBoldText(true);c.drawText(tint==MINT?"SD2":"SD1",12,36,p);
        }
    }
    public void onCreate(Bundle b){
        super.onCreate(b);shelf=new Shelf(this);
        if(b!=null){target=b.getString("target");selected=b.getString("selected");page=b.getInt("page");}
        getWindow().setStatusBarColor(INK);getWindow().setNavigationBarColor(INK);showPage();
    }
    public void onSaveInstanceState(Bundle b){b.putString("target",target);b.putString("selected",selected);b.putInt("page",page);super.onSaveInstanceState(b);}
    public void onConfigurationChanged(Configuration cfg){super.onConfigurationChanged(cfg);showPage();}
    public void onBackPressed(){if(busy)return;if(page!=0)go(0);else finish();}
    public void onDestroy(){work.shutdown();super.onDestroy();}
    protected void onResume(){super.onResume();if(!busy)showPage();}
    void go(int n){page=n;showPage();}
    void showPage(){
        if(isDestroyed())return;
        String unit=shelf.machine(shelf.current());
        if(!busy)orient(unit);
        Configuration cfg=getResources().getConfiguration();
        landscape=cfg.screenWidthDp>=640&&shelf.orientation(unit)!=1;
        LinearLayout shell=row(false);shell.setBackgroundColor(PAPER);
        shell.setOnApplyWindowInsetsListener((v,insets)->{
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout top=row(true);top.setPadding(dp(10),dp(6),dp(10),dp(6));top.setBackgroundColor(INK);
        ImageView logo=new ImageView(this);logo.setImageResource(getApplicationInfo().icon);
        put(top,logo,dp(38),dp(38),0,0);put(top,text("chameleon-land",18,PAPER,true),0,-2,1,0);
        top.addView(text(gb(shelf.cards.getUsableSpace())+" free",12,MINT,true));shell.addView(top,-1,-2);
        if(!busy){
            LinearLayout tabs=row(true);tabs.setPadding(dp(8),dp(4),dp(8),0);
            String[] names={"Workbench","Cards","Firmware"};
            for(int i=0;i<3;i++){int n=i;put(tabs,button(names[i],i==page?INK:PAPER,()->go(n)),0,-2,1,2);}
            shell.addView(tabs,-1,-2);
        }
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        body=row(false);body.setGravity(Gravity.TOP);body.setPadding(dp(12),dp(8),dp(12),dp(24));
        sc.addView(body);put(shell,sc,-1,0,1,0);
        if(busy){
            ProgressBar bar=new ProgressBar(this);put(body,bar,-1,dp(60),0,20);note=text(progress,19,INK,true);note.setGravity(Gravity.CENTER);body.addView(note,-1,-2);
            body.addView(text("Keep the app open until this finishes.",14,INK,false));
            if(online){
                transfer=text(cancelled?"Cancelling…":transferLine,15,INK,true);
                transfer.setGravity(Gravity.CENTER);
                body.addView(transfer,-1,-2);
                put(body,button("Cancel flash",0xffffffff,()->{
                    synchronized(Bench.this){
                        if(committed)return;
                        cancelled=true;transfer.setText("Cancelling…");
                    }
                }),-1,-2,0,6);
            }
        }else if(page==0)bench();
        else if(page==1)cards();
        else firmware();
        shelf.display(this,shell,unit);
    }
    String gb(long bytes){return String.format(Locale.ROOT,bytes>=1000000000?"%.1f GB":"%.1f MB",bytes/(bytes>=1000000000?1e9:1e6));}
    void bench(){
        String id=shelf.current(),unit=shelf.machine(id);boolean empty=id.isEmpty(),blank=unit.isEmpty();
        Configuration size=getResources().getConfiguration();
        boolean roomy=size.screenHeightDp>=600;
        boolean tablet=roomy&&size.screenWidthDp>=720&&landscape;
        String model=blank?"RG35XX-H":shelf.model(empty?unit:id);
        LinearLayout main=row(landscape),left=row(false),right=row(false);
        int surface=0xffdae0d7;
        if(!blank&&shelf.pref.getInt(unit+".form",0)==0)
            surface=new int[]{surface,0xfff0d9e1,0xffcce4ef,0xffeedebd}[shelf.pref.getInt(unit+".color",0)];
        left.setBackground(bg(surface,EDGE));left.setPadding(dp(12),dp(9),dp(12),dp(12));
        String device=shelf.pref.getString(unit+".device",retail(model));
        TextView title=text(blank?"Choose a handheld   ▾":device+"   ▾",19,INK,true);
        action(title,surface,this::devices);
        left.addView(title,-1,-2);
        Deck art=new Deck(this,model,empty?null:shelf.name(id));
        if(!blank){
            art.form=shelf.pref.getInt(unit+".form",0);
            art.color=shelf.pref.getInt(unit+".color",0);
            art.bounds=shelf.pref.getString(unit+".screen",Deck.resolution(model));
            art.setFocusable(true);
            art.setContentDescription("Edit "+device);
            art.setOnClickListener(v->device(unit));
        }
        else art.setOnClickListener(v->catalogue(false));
        put(left,art,-1,dp(tablet?236:roomy?184:landscape?155:148),0,2);
        put(left,button(blank?"Choose a model":empty?"Flash a system card":"▶    Power on",empty?RED:MINT,()->{
            if(blank)catalogue(false);else if(empty)firmwareFor(model);else power(id);
        }),-1,-2,0,1);
        if(landscape){put(main,left,0,-2,1,3);put(main,right,0,-2,1,3);}
        else{put(main,left,-1,-2,0,3);put(main,right,-1,-2,0,3);}
        body.addView(main,-1,-2);
        if(tablet){
            TextView title2=text(blank?"Get started":"Card slots",21,INK,true);
            put(right,title2,-1,-2,0,4);
        }
        if(blank){
            entry(right,"Set up a handheld","Choose a model, screen and controls.",0,this::devices);
            entry(right,"System cards","Insert a card from your shelf.",RED,()->go(1));
            entry(right,"Games card","Make a reusable card for games and saves.",MINT,()->go(1));
            if(roomy)racks(unit,true);
            return;
        }
        if(empty){
            entry(right,"Insert system card","SD1   /   "+Shelf.hardware(model),RED,()->compatible(model));
            String data=shelf.game(unit);
            entry(right,data.isEmpty()?"Insert games card":shelf.name(data),"SD2   /   Default for new cards",MINT,()->chooseData(unit));
        }else{
            entry(right,shelf.name(id),"SD1   /   System   ·   "+Overlay.title(model),RED,()->manage(id));
            String data=shelf.game(id);
            entry(right,data.isEmpty()?"Insert games card":shelf.name(data),data.isEmpty()?"SD2   /   Optional   ·   Using SD1 for games":"SD2   /   "+(shelf.pref.getBoolean(id+".saves",false)?"Games + saves":"Games only"),MINT,()->chooseData(id));
        }
        LinearLayout extra=row(true);
        put(extra,button(empty?"Switch device":"Swap system",0xffffffff,()->{if(empty)devices();else if(unit.startsWith("unit:"))compatible(model);else go(1);}),0,-2,1,3);
        put(extra,button("Controls",0xffffffff,()->controls(unit)),0,-2,1,3);
        right.addView(extra,-1,-2);
        TextView hardware=text(Overlay.chip(model)+"   /   "+shelf.pref.getString(unit+".screen",Deck.resolution(model))+"   /   Edit device",13,0xff50645f,true);
        action(hardware,PAPER,()->device(unit));right.addView(hardware,-1,-2);
        if(roomy)racks(unit,false);
    }
    void section(String title,String link,Runnable fn){
        LinearLayout header=row(true);
        put(header,text(title,18,INK,true),0,-2,1,0);
        put(header,button(link,MINT,fn),-2,-2,0,2);
        put(body,header,-1,-2,0,5);
    }
    void grid(List<View> tiles,int width){
        if(tiles.isEmpty())return;
        int columns=Math.max(1,Math.min(6,(getResources().getConfiguration().screenWidthDp-24)/width));
        if(!landscape)columns=Math.min(columns,2);
        LinearLayout line=null;
        for(int i=0;i<tiles.size();i++){
            if(i%columns==0){line=row(true);line.setBaselineAligned(false);body.addView(line,-1,-2);}
            put(line,tiles.get(i),0,-2,1,4);
        }
        for(int i=tiles.size();i%columns!=0;i++)put(line,new Space(this),0,1,1,4);
    }
    static String retail(String model){
        String name=Shelf.hardware(model);
        if(name.equals("RG34XX-H")||name.equals("RG28XX-H"))name=name.substring(0,6);
        if(name.equals("RGCUBEXX"))name="RG CubeXX";
        return name.startsWith("RG")?"Anbernic "+name.replace('-',' '):name;
    }
    void racks(String current,boolean blank){
        List<View> tiles=new ArrayList<>();
        section(blank?"Choose a model":"My handhelds","All models",()->catalogue(false));
        List<String> items=blank?Arrays.asList("RG35XX-H","RG35XX-SP",Overlay.ALLIUM,Overlay.FLIP,Overlay.A30,"RG40XX-V"):shelf.units();
        for(String unit:items){
            String card=blank?"":shelf.inserted(unit);
            String target=blank?unit:shelf.model(card.isEmpty()?unit:card);
            if(Shelf.hardware(target).equals(Shelf.hardware(Overlay.ROCK)))continue;
            LinearLayout tile=row(false);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(6),dp(8),dp(6),dp(6));
            Deck deck=new Deck(this,target,card.isEmpty()?null:shelf.name(card));
            if(!blank){
                deck.form=shelf.pref.getInt(unit+".form",0);
                deck.color=shelf.pref.getInt(unit+".color",0);
                deck.bounds=shelf.pref.getString(unit+".screen",Deck.resolution(target));
            }
            put(tile,deck,-1,dp(landscape?106:84),0,4);
            String name=blank||shelf.label(unit).equals(Shelf.hardware(target))?retail(target):shelf.label(unit);
            TextView caption=text(name,15,INK,true);caption.setGravity(Gravity.CENTER);
            tile.addView(caption,-1,-2);
            String subtitle=blank?Overlay.chip(target):card.isEmpty()?"Empty SD1":Overlay.title(target);
            TextView subtitleView=text(subtitle,13,0xff415851,false);subtitleView.setGravity(Gravity.CENTER);
            tile.addView(subtitleView,-1,-2);
            action(tile,unit.equals(current)?MINT:0xffffffff,()->{
                if(blank)shelf.selectUnit(target);else shelf.openUnit(unit);
                go(0);
            });
            tiles.add(tile);
        }
        grid(tiles,162);
        if(blank)return;
        tiles.clear();
        section("System cards","Flash image",this::flash);
        for(String id:shelf.list(false)){
            String system=shelf.model(id);
            LinearLayout tile=row(true);
            tile.setPadding(dp(8),dp(10),dp(6),dp(10));
            put(tile,new Chip(this,RED),dp(44),dp(53),0,3);
            LinearLayout info=row(false);
            String label=shelf.name(id);
            if(label.equals(Overlay.title(system)+" "+Shelf.hardware(system)))label=Overlay.title(system);
            info.addView(text(label,15,INK,true));
            info.addView(text(Shelf.hardware(system),12,0xff415851,false));
            put(tile,info,0,-2,1,1);
            boolean inserted=id.equals(shelf.current());
            action(tile,inserted?MINT:0xffffffff,()->{if(inserted)manage(id);else insert(id);});
            tiles.add(tile);
        }
        grid(tiles,226);
        section("Games & saves","New card",this::newGames);
        for(String data:shelf.list(true)){
            String owner=shelf.slotOwner();
            boolean active=data.equals(shelf.game(owner));
            entry(body,shelf.name(data),active?"Inserted   ·   Manage":"Insert into "+shelf.label(current),MINT,()->{if(active)manage(data);else attach(owner,data);});
        }
    }
    void compatible(String model){
        ArrayList<String> ids=shelf.list(false);
        ids.removeIf(id->!Shelf.hardware(shelf.model(id)).equals(Shelf.hardware(model)));
        List<String> names=new ArrayList<>();
        for(String id:ids){
            String owner=shelf.machine(id);
            names.add(shelf.name(id)+(id.equals(shelf.inserted(owner))?"   ·   In "+shelf.label(owner):"   ·   "+Overlay.title(shelf.model(id))));
        }
        names.add("Flash a new system card");
        menu(Shelf.hardware(model)+"   /   SD1",names,i->{
            if(i==ids.size())firmwareFor(model);
            else insert(ids.get(i));
        });
    }
    void insert(String id){
        String from=shelf.machine(id),to=shelf.machine(shelf.current());
        if(to.startsWith("unit:")&&!to.equals(from)&&id.equals(shelf.inserted(from))&&Shelf.hardware(shelf.model(to)).equals(Shelf.hardware(shelf.model(id)))){
            new AlertDialog.Builder(this).setTitle("Move "+shelf.name(id)+"?")
                .setMessage("SD1 in "+shelf.label(from)+" will be empty. Any card replaced in "+shelf.label(to)+" stays on the shelf.")
                .setPositiveButton("Move card",(d,w)->{shelf.insert(id);go(0);}).setNegativeButton("Cancel",null).show();
        }else{shelf.insert(id);go(0);}
    }
    void device(String id){
        String model=shelf.model(id);
        List<String> options=new ArrayList<>(Arrays.asList("Name this handheld","Shell shape","Shell finish","Display bounds","Orientation","Use image defaults","Choose another handheld","Build another like this"));
        options.add("Adreno acceleration   /   "+(shelf.pref.getBoolean(id+".gpu",true)?"Auto":"Off"));
        options.add("Disk suspend (beta)   /   "+(shelf.pref.getBoolean(id+".disk",false)?"On · software graphics":"Off"));
        if(id.startsWith("unit:"))options.add("Remove handheld");
        menu("Device   /   "+Shelf.hardware(model),options,i->{
            if(i==8){
                shelf.pref.edit().putBoolean(id+".gpu",!shelf.pref.getBoolean(id+".gpu",true)).apply();
                toast("Graphics preference updated for the next launch");return;
            }
            if(i==9){
                if(android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE)!=4096){toast("Disk suspend requires 4 KB memory pages");return;}
                boolean on=!shelf.pref.getBoolean(id+".disk",false);
                shelf.pref.edit().putBoolean(id+".disk",on).apply();
                toast(on?"Experimental · Supernova, MinUI on Flip and Smart Pro, and NextUI. Save in game too.":"Disk suspend off");return;
            }
            if(i==10){
                new AlertDialog.Builder(this).setTitle("Remove "+shelf.label(id)+"?")
                    .setMessage("This clears the handheld’s settings and controls. All system cards, games and saves stay on the shelf.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Remove handheld",(d,w)->{shelf.forgetUnit(id);go(0);}).show();return;
            }
            if(i==7){custom(model);return;}
            if(i==6){devices();return;}
            if(i==0){ask("Handheld name",shelf.pref.getString(id+".device",model.split(" / ")[0]),v->{shelf.set(id+".device",v);showPage();});return;}
            if(i==5){
                SharedPreferences.Editor edit=shelf.pref.edit();
                for(String key:new String[]{"device","form","color","screen","orientation","gpu","disk"})edit.remove(id+"."+key);
                edit.apply();orient(id);showPage();return;
            }
            if(i==3){
                ask("Display bounds in pixels (width x height)",shelf.pref.getString(id+".screen",Deck.resolution(model)),v->{
                    if(!v.matches("[0-9]{2,4} *[xX×] *[0-9]{2,4}")){toast("Enter a size like 640 x 480");return;}
                    String[] size=v.split(" *[xX×] *");
                    int w=Integer.parseInt(size[0]),h=Integer.parseInt(size[1]);
                    if(w<96||h<96||w>4096||h>4096||w>3*h||h>3*w){toast("Use 96–4096 pixels and an aspect ratio within 3:1");return;}
                    shelf.set(id+".screen",w+" × "+h);showPage();
                });return;
            }
            String key=i==1?"form":i==2?"color":"orientation";
            menu(i==1?"Shell shape":i==2?"Finish":"Orientation",i==1?Arrays.asList("Model photo","Custom horizontal","Custom vertical","Custom clamshell"):i==2?Arrays.asList("Graphite","Berry","Ocean","Sand"):Arrays.asList("Follow Android","Portrait","Landscape"),n->{
                shelf.pref.edit().putInt(id+"."+key,n).apply();orient(id);showPage();
            });
        });
    }
    void orient(String id){
        setRequestedOrientation(shelf.orientation(id));
    }
    void cards(){
        LinearLayout actions=row(true);
        put(actions,button("＋ Flash image",RED,this::flash),0,-2,1,3);
        put(actions,button("＋ Games card",MINT,this::newGames),0,-2,1,3);
        body.addView(actions,-1,-2);
        for(boolean data:new boolean[]{false,true}){
            body.addView(text(data?"Games & saves":"System cards",18,INK,true));
            ArrayList<String> ids=shelf.list(data);
            if(ids.isEmpty())body.addView(text(data?"A games card can move between systems.":"Flash a firmware image to get started.",14,INK,false));
            for(String id:ids){
                String owner=shelf.machine(id);
                boolean active=id.equals(shelf.current())||id.equals(shelf.game(shelf.slotOwner()));
                String location=active?"Inserted   ·   ":!data&&id.equals(shelf.inserted(owner))?"In "+shelf.label(owner)+"   ·   ":"";
                entry(body,shelf.name(id),location+(data?"Shared data":Shelf.hardware(shelf.model(id))+"   ·   "+Overlay.title(shelf.model(id))),data?MINT:RED,()->manage(id));
            }
        }
        put(body,button("Restore games and saves from ZIP",0xffffffff,()->pick(3)), -1,-2,0,4);
    }
    void newGames(){ask("Name your games card","Games "+(shelf.list(true).size()+1),name->{
        try{String data=shelf.createData(name);if(!shelf.slotOwner().isEmpty())attach(shelf.slotOwner(),data);else go(1);}
        catch(Exception e){error(e);}
    });}
    void attach(String id,String data){
        String hint=id.startsWith("unit:")?"New system cards for this handheld will use this games card. Existing SD2 choices stay in place.":"Games will come from this card. The system card’s library stays on SD1 and returns when you eject SD2.";
        new AlertDialog.Builder(this).setTitle("Insert "+shelf.name(data)+"?").setMessage(hint+" Share saves only with compatible cores.")
            .setPositiveButton("Games + saves",(d,i)->mount(id,data,true)).setNeutralButton("Games only",(d,i)->mount(id,data,false)).setNegativeButton("Cancel",(d,i)->showPage()).show();
    }
    void mount(String id,String data,boolean saves){shelf.set(id+".sd",data);shelf.pref.edit().putBoolean(id+".saves",saves).apply();go(0);}
    void power(String id){
        String model=shelf.model(id);
        if(Overlay.station(model)||Overlay.ONION.equals(model)){
            String data=shelf.game(id);
            File dir=shelf.dir(data.isEmpty()?id:data);
            boolean ready=false;
            for(String[] lib:Overlay.LIBRARIES){
                File folder=new File(dir,data.isEmpty()?"root/"+Overlay.medium(model)+"/"+Overlay.romPath(model,lib):"ROMS/"+lib[1]);
                String[] files=folder.list((parent,name)->name.toLowerCase(Locale.ROOT).matches(".+\\.("+lib[0]+")"));
                if(files!=null&&files.length>0){ready=true;break;}
            }
            if(!ready){
                new AlertDialog.Builder(this).setTitle("Add a game to start "+Overlay.title(model))
                    .setMessage("Add games to "+shelf.name(data.isEmpty()?id:data)+" or insert another games card.")
                    .setNeutralButton("Games cards",(d,i)->chooseData(id))
                    .setPositiveButton("Add ROMs",(d,i)->{selected=id;startActivityForResult(Shelf.gamePicker(),5);}).show();
                return;
            }
        }
        Intent play=new Intent(this,Player.class).putExtra("card",id);
        File marker=new File(shelf.dir(id),"root/cham-snap/ready");
        if(Player.canSave(model)&&Shelf.regular(marker)){
            boolean matches=Player.compatible(shelf,id);
            AlertDialog.Builder choice=new AlertDialog.Builder(this).setTitle("Suspended session")
                .setMessage(matches?"Resume the saved program or discard it and boot fresh?":"Reinsert the original games card and restore its save settings to resume.")
                .setNegativeButton("Cancel",null)
                .setNeutralButton("Discard and boot",(d,i)->startActivity(play.putExtra("discard",true)));
            if(matches)choice.setPositiveButton("Resume",(d,i)->startActivity(play.putExtra("restore",true)));
            choice.show();return;
        }
        startActivity(play);
    }
    void chooseData(String id){
        ArrayList<String> ids=shelf.list(true);ArrayList<String> opts=new ArrayList<>();
        for(String card:ids)opts.add(shelf.name(card));
        opts.add("Create games card");opts.add("Eject and use SD1");
        menu("Games card",opts,i->{if(i<ids.size())attach(id,ids.get(i));else if(i==ids.size())newGames();else mount(id,"",false);});
    }
    void manage(String id){
        selected=id;boolean data=shelf.model(id).equals("data");
        TextView details=text("Measuring storage…",14,PAPER,false);details.setPadding(dp(22),dp(8),dp(20),dp(8));
        String[] actions=data?new String[]{"Insert into current device","Rename","Back up data","Eject","Delete card","Add ROMs"}:new String[]{"Insert system card","Rename","Back up data","Eject","Delete card"};
        LinearLayout opts=row(false);opts.addView(details);
        ScrollView scroll=new ScrollView(this);scroll.addView(opts);
        AlertDialog box=new AlertDialog.Builder(this).setTitle(shelf.name(id)).setView(scroll).setNegativeButton("Close",null).create();
        for(int n:data?new int[]{0,5,1,2,3,4}:new int[]{0,1,2,3,4}){
            TextView t=button(actions[n],n==4?0xffffd6c4:PAPER,()->{
                box.dismiss();
                switch(n){
                case 0:
                    if(data){if(shelf.slotOwner().isEmpty())toast("Choose a handheld first");else attach(shelf.slotOwner(),id);}
                    else insert(id);break;
                case 1:ask("Rename card",shelf.name(id),name->{shelf.set(id+".name",name);showPage();});break;
                case 2:backup(id);break;
                case 3:
                    if(data&&id.equals(shelf.game(shelf.slotOwner())))mount(shelf.slotOwner(),"",false);
                    else if(!data&&id.equals(shelf.inserted(shelf.machine(id)))){shelf.eject(id);showPage();}
                    else toast("Already ejected");break;
                case 4:new AlertDialog.Builder(this).setTitle("Delete "+shelf.name(id)+"?").setMessage("This permanently removes this virtual card and everything on it. Other cards and the original download stay intact. Backups include card data, not the system image.")
                    .setPositiveButton("Back up first",(d,w)->backup(id)).setNeutralButton("Delete card",(d,w)->task("Removing card",()->shelf.delete(id))).setNegativeButton("Cancel",null).show();
                }
                if(n==5)startActivityForResult(Shelf.gamePicker(),4);
            });put(opts,t,-1,-2,0,2);
        }
        box.show();work.execute(()->{long bytes=Shelf.size(shelf.dir(id));runOnUiThread(()->details.setText(gb(bytes)+"   ·   "+(data?"Games card":shelf.model(id))));});
    }
    void controls(String id){
        String key=id+".pad";
        boolean on=shelf.pref.getBoolean(key,false);
        menu("On-screen controls",Arrays.asList(on?"Hide controls":"Show controls","Arrange buttons","Size","Opacity",shelf.pref.getBoolean(id+".swap",false)?"Restore A and B":"Swap A and B","Reset both layouts"),i->{
            if(i==1){startActivity(new Intent(this,PadEditor.class).putExtra("card",id));return;}
            SharedPreferences.Editor e=shelf.pref.edit();
            if(i==0)e.putBoolean(key,!on);
            if(i==2||i==3){
                menu(i==2?"Button size":"Opacity",i==2?Arrays.asList("Small","Medium","Large"):Arrays.asList("35%","60%","90%"),n->
                    e.putInt(id+(i==2?".size":".alpha"),n).putBoolean(key,true).apply());return;
            }
            if(i==4)e.putBoolean(id+".swap",!shelf.pref.getBoolean(id+".swap",false));
            if(i==5)e.remove(key).remove(id+".size").remove(id+".alpha").remove(id+".swap").remove(id+".tall").remove(id+".wide");
            e.apply();toast("Controls updated");
        });
    }
    void menu(String title,List<String> choices,IntConsumer fn){
        new AlertDialog.Builder(this).setTitle(title).setItems(choices.toArray(new String[0]),(d,i)->fn.accept(i)).show();
    }
    void ask(String title,String initial,Consumer<String> fn){
        EditText field=new EditText(this);field.setText(initial);field.setSelectAllOnFocus(true);field.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle(title).setView(field).setPositiveButton("Save",(d,i)->{
            String value=field.getText().toString().trim();
            if(value.isEmpty()||value.length()>48)toast("Choose 1–48 characters");else fn.accept(value);
        }).setNegativeButton("Cancel",null).show();
    }
    void flash(){
        menu("New system card",Arrays.asList("Choose a handheld","muOS   /   Supernova Full R2","MinUI   /   Base ZIP","NextUI   /   H700 base ZIP","spruceOS   /   Miyoo Flip","ROCKNIX   /   RK3566 Generic","Allium   /   Miyoo Mini","KNULLI   /   RG35XX-H","Batocera   /   RG35XX-H","ArkOS   /   RGB30","Onion   /   GameSwitcher"),i->{
            if(i==10){flashZip(Overlay.ONION);return;}
            if(i==9){flashZip(Overlay.ARK);return;}
            if(i==8){flashZip(Overlay.BAT);return;}
            if(i==7){flashZip(Overlay.KNULLI);return;}
            if(i==6){flashZip(Overlay.ALLIUM);return;}
            if(i==5){flashZip(Overlay.ROCK);return;}
            if(i==4){flashZip(Overlay.SPRUCE);return;}
            if(i==0){devices();return;}
            if(i==1){flashMu();return;}
            if(i==2){
                List<String> choices=Arrays.asList(Overlay.MINI,Overlay.FLIP,Overlay.RGB,Overlay.A30);
                menu("MinUI target",choices,n->flashZip(choices.get(n)));return;
            }
            flashZip(Overlay.NEXT);
        });
    }
    void custom(String model){
        ask("Name your "+Shelf.hardware(model)+" build",Shelf.hardware(model)+" Custom",name->{
            shelf.customUnit(model,name);go(0);device(shelf.machine(""));
        });
    }
    void devices(){
        List<String> units=shelf.units();
        ScrollView scroll=new ScrollView(this);
        LinearLayout list=row(false);scroll.addView(list);
        AlertDialog picker=new AlertDialog.Builder(this).setTitle("My handhelds").setView(scroll).setNegativeButton("Close",null).create();
        LinearLayout buttons=row(true);
        put(buttons,button("All models",MINT,()->{picker.dismiss();catalogue(false);}),0,-2,1,3);
        put(buttons,button("Custom build",RED,()->{picker.dismiss();catalogue(true);}),0,-2,1,3);
        list.addView(buttons);
        if(units.isEmpty())list.addView(text("Start with a preset or pick a base board for your own build. Your handhelds will appear here.",14,PAPER,false));
        for(String unit:units){
            String model=shelf.model(unit),card=shelf.inserted(unit);
            LinearLayout item=row(true);
            Deck art=new Deck(this,card.isEmpty()?model:shelf.model(card),card.isEmpty()?null:shelf.name(card));
            art.form=shelf.pref.getInt(unit+".form",0);
            art.color=shelf.pref.getInt(unit+".color",0);
            art.bounds=shelf.pref.getString(unit+".screen",Deck.resolution(model));
            put(item,art,dp(104),dp(82),0,5);
            LinearLayout info=row(false);
            info.addView(text(shelf.label(unit),16,INK,true));
            info.addView(text(Overlay.chip(model)+"   /   "+art.bounds,12,INK,false));
            info.addView(text(card.isEmpty()?"Empty SD1":shelf.name(card),13,INK,true));
            put(item,info,0,-2,1,2);
            action(item,unit.equals(shelf.machine(shelf.current()))?MINT:PAPER,()->{picker.dismiss();shelf.openUnit(unit);go(0);});
            put(list,item,-1,-2,0,3);
        }
        picker.show();
    }
    void catalogue(boolean build){
        ScrollView scroll=new ScrollView(this);
        LinearLayout list=row(false);scroll.addView(list);
        AlertDialog picker=new AlertDialog.Builder(this).setTitle(build?"Choose a base board":"Choose a handheld").setView(scroll).setNegativeButton("Cancel",null).create();
        if(build)list.addView(text("The board determines which firmware fits. Customize the shell, display and controls separately.",14,PAPER,false));
        List<String> targets=new ArrayList<>(Arrays.asList("RG35XX-H","RG35XX-SP",Overlay.ALLIUM,Overlay.FLIP,Overlay.A30));
        for(String name:shelf.hashes.keySet())if(!targets.contains(name))targets.add(name);
        Collections.addAll(targets,Overlay.RGB,Overlay.MINI,Overlay.ROCK);
        for(String name:targets){
            LinearLayout item=row(true);item.setPadding(dp(8),dp(5),dp(8),dp(5));
            put(item,new Deck(this,name,null),dp(98),dp(70),0,3);
            LinearLayout label=row(false);
            String choices=name.equals("RG35XX-H")?"muOS  •  NextUI  •  KNULLI  •  Batocera":name.equals(Overlay.A30)?"MinUI   ·   ARM32 required":name.equals(Overlay.FLIP)?"MinUI  •  spruceOS":Overlay.supported(name)?Overlay.title(name):"muOS";
            label.addView(text(retail(name),17,INK,true));
            label.addView(text(Overlay.chip(name)+"   /   "+Deck.resolution(name),12,0xff536362,false));
            label.addView(text(name.equals(Overlay.RGB)?"MinUI  •  ArkOS":name.equals(Overlay.ALLIUM)?"Allium  •  Onion GameSwitcher":choices,13,INK,true));
            put(item,label,0,-2,1,2);
            action(item,PAPER,()->{
                picker.dismiss();
                if(build)custom(name);else{shelf.selectUnit(name);go(0);}
            });
            put(list,item,-1,-2,0,3);
        }
        picker.show();
    }
    void firmwareFor(String name){
        name=Shelf.hardware(name);
        if(name.equals(Shelf.hardware(Overlay.ALLIUM))){menu(name,Arrays.asList("Allium","Onion GameSwitcher"),n->flashZip(n==0?Overlay.ALLIUM:Overlay.ONION));return;}
        if(name.equals("RG35XX-H"))menu(name,Arrays.asList("muOS Supernova","NextUI","KNULLI Gladiator II","Batocera 44"),n->{if(n==0)image("RG35XX-H");else flashZip(n==1?Overlay.NEXT:n==2?Overlay.KNULLI:Overlay.BAT);});
        else if(name.equals(Overlay.FLIP))menu(name,Arrays.asList("MinUI","spruceOS"),n->flashZip(n==0?Overlay.FLIP:Overlay.SPRUCE));
        else if(name.equals(Overlay.RGB))menu(name,Arrays.asList("MinUI","ArkOS 2.0"),n->flashZip(n==0?Overlay.RGB:Overlay.ARK));
        else if(name.equals(Shelf.hardware(Overlay.ROCK)))flashZip(Overlay.ROCK);
        else if(Overlay.supported(name))flashZip(name);
        else image(name);
    }
    void flashZip(String name){
            target=name;
            boolean next=name.equals(Overlay.NEXT);
            if(Overlay.needs32(name)&&!Overlay.arm32()){
                new AlertDialog.Builder(this).setTitle(name).setMessage("This Android device does not advertise native ARM32 support. The selected firmware requires it.").setPositiveButton("Close",null).show();return;
            }
            if(base()==null){
                new AlertDialog.Builder(this).setTitle("Prepare Linux libraries").setMessage("Flash a Supernova card first. Its tools and libraries are needed to install "+Overlay.title(name)+". Your current cards will stay on the shelf.")
                    .setPositiveButton("Choose muOS image",(d,i)->flashMu()).setNegativeButton("Cancel",null).show();return;
            }
            if(Overlay.needsMesa(name)||Overlay.needs32(name)){
                boolean want32=Overlay.needs32(name),ready=false;
                for(String id:shelf.list(false)){
                    String system=shelf.model(id);
                    if(want32?(Overlay.ROCK.equals(system)||Overlay.needs32(system))&&Shelf.regular(new File(shelf.dir(id),"root/usr/lib32/ld-linux-armhf.so.3")):Overlay.ROCK.equals(system)){ready=true;break;}
                }
                if(!ready){
                    new AlertDialog.Builder(this).setTitle("Prepare ROCKNIX").setMessage(Overlay.title(name)+" needs "+(want32?"32-bit libraries from a ROCKNIX card flashed with version 0.7.0 or later.":"software graphics libraries from ROCKNIX.")+" Flash ROCKNIX first, then return to this image.")
                        .setPositiveButton("Flash ROCKNIX",(d,i)->flashZip(Overlay.ROCK)).setNegativeButton("Cancel",null).show();return;
                }
            }
            if(name.equals(Overlay.ONION)){
                sourceDialog(name,"Onion   /   GameSwitcher","Use Onion-v4.3.1-1.zip. Allow 2.2 GB free. Starts in Onion’s GameSwitcher with up to 100 games from the inserted card. MainUI is unavailable.","https://github.com/OnionUI/Onion/releases/download/v4.3.1-1/Onion-v4.3.1-1.zip");return;
            }
            if(name.equals(Overlay.ALLIUM)){
                sourceDialog(name,"Allium   /   Miyoo Mini","Use the 1.0.2 ARMv7 release ZIP. Allow 2.2 GB free.","https://github.com/goweiwen/Allium/releases/download/v1.0.2/allium-armv7-unknown-linux-gnueabihf.zip");return;
            }
            if(name.equals(Overlay.ARK)){
                sourceDialog(name,"ArkOS 2.0   /   RGB30","Use ArkOS_RGB30_v2.0_02092025.img.xz from the project wiki. Allow 1.6 GB free. Only required Linux blocks are retained.","https://drive.usercontent.google.com/download?id=1_rYO1qe_T1GxZMUZdeXVP_kLgxEJPqHl&export=download&confirm=t");return;
            }
            if(name.equals(Overlay.BAT)){
                sourceDialog(name,"Batocera 44   /   RG35XX-H","Use the original 20261116 .img.gz. Allow 4 GB free.","https://updates.batocera.org/anbernic-rg35xx-h/stable/last/batocera-h700-anbernic-rg35xx-h-44-20261116.img.gz");return;
            }
            if(name.equals(Overlay.KNULLI)){
                new AlertDialog.Builder(this).setTitle("KNULLI   /   RG35XX-H")
                    .setMessage("Experimental. Install Supernova for extraction and ROCKNIX for software graphics first. Download the three RG35XX-H Gladiator II 7z parts and extract together. Choose the resulting .img.gz with 4 GB free.")
                    .setPositiveButton("Choose image",(d,j)->{if(base()==null)toast("Install Supernova first");else pick(1);})
                    .setNeutralButton("Downloads",(d,j)->url("https://github.com/knulli-cfw/distribution/releases/tag/20250813")).show();return;
            }
            if(name.equals(Overlay.ROCK)){
                sourceDialog(name,"ROCKNIX   /   RK3566 Generic","Use the 20261201 Generic .img.gz. Allow 3.2 GB free.","https://github.com/ROCKNIX/distribution/releases/download/20261202/ROCKNIX-RK3566.aarch64-20261201-Generic.img.gz");return;
            }
            if(name.equals(Overlay.SPRUCE)){
                sourceDialog(name,"spruceOS   /   Miyoo Flip","Use spruceV4.7.0.7z. Install the ARM64 PyUI runtime and selected cores. Allow 4.1 GB free.","https://github.com/spruceUI/spruceOS/releases/download/v4.7.0/spruceV4.7.0.7z");return;
            }
            String file=next?"NextUI-20261013-0-base.zip":"MinUI-20251127-1-base.zip";
            String source=next?"LoveRetro/NextUI/releases/download/v6.15.0/":"shauninman/MinUI/releases/download/v20251127-1/";
            sourceDialog(name,Overlay.title(name)+"   /   "+Shelf.hardware(name),"Use "+file+". Allow 1.3 GB free.","https://github.com/"+source+file);
    }
    void sourceDialog(String model,String title,String details,String address){
        String host=Uri.parse(address).getHost();
        new AlertDialog.Builder(this).setTitle(title)
            .setMessage(details+"\n\nFlash online from "+host+" or choose your own file. Only the listed release passes verification.")
            .setPositiveButton("Flash online",(d,i)->install(model,null,address))
            .setNeutralButton("Choose file",(d,i)->{target=model;pick(1);})
            .setNegativeButton("Browser",(d,i)->url(address)).show();
    }
    File base(){
        for(String id:shelf.list(false))if(!Overlay.supported(shelf.model(id)))return new File(shelf.dir(id),"root");
        return null;
    }
    void flashMu(){
        List<String> devices=new ArrayList<>(shelf.hashes.keySet());
        devices.remove("RG35XX-H");devices.add(0,"RG35XX-H");
        List<String> captions=new ArrayList<>();
        for(String name:devices)captions.add(name+"    "+Deck.resolution(name)+(name.matches("RG35XX-(H|SP)")?"    GB tested":"    GBA tested"));
        menu("Select the image’s target",captions,i->image(devices.get(i)));
    }
    void image(String name){
            target=name;
            sourceDialog(name,"Flash "+name,"Use the original muOS Supernova 2612 Full R2 .img.xz. Allow 8.2 GB free.","https://github.com/MustardOS/release/releases/download/2612_SUPERNOVA_FULL_R2/MustardOS_Anbernic-"+name+"_2612_979c89724.img.xz");
    }
    void url(String address){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(address)));}
        catch(ActivityNotFoundException e){toast("No browser installed");}
    }
    void firmware(){
        body.addView(text("Install on a new card",18,INK,true));
        entry(body,"Choose a handheld","Anbernic   ·   Miyoo   ·   Powkiddy   ·   TrimUI",RED,this::devices);
        entry(body,"Choose firmware","Download or import an SD image, ZIP or 7z archive",0,this::flash);
        body.addView(text("Upstream downloads",18,INK,true));
        body.addView(text("These links follow the projects. A listing does not mean this build can boot it.",13,INK,false));
        for(String[] item:new String[][]{
            {"MustardOS","Current releases","https://muos.dev/release/current"},
            {"KNULLI","RG35XX-H   ·   Gladiator II experimental import","https://knulli.org/play/install/"},
            {"MinUI","Base system and SD files","https://github.com/shauninman/MinUI/releases"},
            {"NextUI","TrimUI and Anbernic H700","https://github.com/LoveRetro/NextUI/releases"},
            {"Onion","Miyoo Mini   ·   GameSwitcher requires ARM32","https://github.com/OnionUI/Onion/releases"},
            {"Allium","Miyoo Mini   ·   1.0.2 requires ARM32","https://github.com/goweiwen/Allium/releases"},
            {"spruceOS","Miyoo Flip   ·   4.7.0 import supported","https://github.com/spruceUI/spruceOS/releases"},
            {"ROCKNIX","RK3566 Generic   ·   20261201 import supported","https://github.com/ROCKNIX/distribution/releases"},
            {"ArkOS","RGB30   ·   02092025","https://github.com/christianhaitian/arkos/wiki"},
            {"Batocera","RG35XX-H   ·   44","https://batocera.org/download"},
            {"Retro Game Corps","Anbernic XX setup guide","https://retrogamecorps.com/2024/06/07/anbernic-rg35xx-family-starter-guide/"},
            {"Retro Game Corps","Miyoo Mini and Onion setup guide","https://retrogamecorps.com/2022/01/27/miyoo-mini-onion-guide/"},
            {"Retro Game Corps","Powkiddy RGB30 setup guide","https://retrogamecorps.com/2023/10/27/powkiddy-rgb30-starter-guide/"}
        })entry(body,item[0]+"  ↗",item[1],0,()->url(item[2]));
        body.addView(text("Handheld photos",18,INK,true));
        entry(body,"Retrosizer  ↗","Device photos and size comparisons",0,()->url("https://retrosizer.com/"));
        entry(body,"Retro Catalog  ↗","Device photos and specifications",0,()->url("https://retrocatalog.com/"));
    }
    void pick(int request){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),request);}
    void backup(String id){
        selected=id;startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Chameleon-"+shelf.name(id).replaceAll("[^a-zA-Z0-9-]","_")+".zip"),2);
    }
    public void onActivityResult(int req,int result,Intent intent){
        super.onActivityResult(req,result,intent);if(result!=RESULT_OK||intent==null)return;
        if(req==5){
            String id=selected,data=shelf.game(id);
            task("Adding ROMs",()->completion=shelf.importGames(intent,shelf.dir(id),data.isEmpty()?null:shelf.dir(data),shelf.model(id)));
            return;
        }
        if(req==4){
            File games=shelf.dir(selected);
            task("Adding ROMs",()->completion=shelf.importGames(intent,null,games,"data"));
            return;
        }
        if(intent.getData()==null)return;
        Uri uri=intent.getData();
        if(req==1)install(target,uri,null);
        else if(req==2)task("Writing card backup",()->shelf.backup(selected,uri));
        else if(req==3)task("Restoring to a new games card",()->{shelf.restore(uri,"Restored games");page=1;});
    }
    InputStream download(String address)throws IOException{
        javax.net.ssl.HttpsURLConnection connection=(javax.net.ssl.HttpsURLConnection)new java.net.URL(address).openConnection();
        connection.setConnectTimeout(20000);connection.setReadTimeout(60000);
        connection.setRequestProperty("Accept-Encoding","identity");
        try{
            if(connection.getResponseCode()!=200)throw new IOException("Download unavailable. Choose the supported local image instead.");
            long total=connection.getContentLengthLong();
            return new FilterInputStream(connection.getInputStream()){
                long received,last;
                void update(int n)throws IOException{
                    if(cancelled)throw new InterruptedIOException();
                    if(n>0)received+=n;
                    long now=SystemClock.elapsedRealtime();
                    if(now-last<500&&n>0&&received!=total)return;
                    last=now;
                    String line=n<0||received==total?"Download complete":gb(received)+(total>0?" of "+gb(total):"")+" downloaded";
                    runOnUiThread(()->{if(online&&!cancelled){transferLine=line;transfer.setText(line);}});
                }
                public int read()throws IOException{
                    int b=super.read();update(b<0?-1:1);return b;
                }
                public int read(byte[] buf,int off,int len)throws IOException{
                    int n=in.read(buf,off,len);update(n);return n;
                }
                public void close()throws IOException{try{super.close();}finally{connection.disconnect();}}
            };
        }catch(IOException e){connection.disconnect();throw e;}
    }
    void install(String profile,Uri uri,String address){
        online=address!=null;cancelled=false;committed=false;
        transferLine="Connecting to the firmware host…";
        task("Preparing "+profile,()->{
            String id=UUID.randomUUID().toString();File slot=shelf.dir(id);
            if(!slot.mkdir())throw new IOException("Could not create card");
            try(InputStream in=uri==null?download(address):getContentResolver().openInputStream(uri)){
                if(in==null)throw new IOException("Could not read image");
                if(Overlay.supported(profile))Overlay.install(this,in,slot,profile,base(),this::progress);
                else new Card(this::progress,shelf.hashes.get(profile)).install(in,slot);
            }catch(Exception e){Card.cleanup(slot);throw e;}
            synchronized(Bench.this){committed=!cancelled;}
            if(cancelled){Card.cleanup(slot);return;}
            shelf.register(id,profile,Overlay.title(profile)+" "+Shelf.hardware(profile));page=0;
        });
    }
    interface Job{void run()throws Exception;}
    void progress(String s){runOnUiThread(()->{progress=s;if(note!=null)note.setText(s);});}
    String completion;
    void task(String msg,Job job){
        completion="Done";
        busy=true;progress=msg;showPage();getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        work.execute(()->{
            Exception problem=null;
            try{job.run();}catch(Exception e){problem=e;}
            Exception failure=problem;
            runOnUiThread(()->{
                if(isDestroyed())return;
                boolean aborted=online&&cancelled;
                online=false;cancelled=false;busy=false;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);showPage();
                if(aborted)toast("Flash cancelled");else if(failure!=null)error(failure);else toast(completion);
            });
        });
    }
    void error(Exception e){new AlertDialog.Builder(this).setTitle("Card operation failed").setMessage(e.getMessage()).setPositiveButton("Close",null).show();}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}
