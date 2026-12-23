package io.github.nuanki.memepulse;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Native, offline editor. Source and edits are stored separately; the catalogue is never modified. */
public final class StudioActivity extends Activity {
    private static final int PICK_VIDEO=71,PICK_AUDIO=72,WHATSAPP=73;
    private StudioStore store;private StudioProject project;
    private final Deque<StudioProject> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private final ExecutorService jobs=Executors.newSingleThreadExecutor(), previews=Executors.newSingleThreadExecutor(), inspection=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Future<?> work,previewTask;private volatile int generation;
    private int operation; private TextView projectTitle; private int bg,surface,subtle,ink,muted,accent,accentInk,border;private boolean dark,busy,playing,reduceMotion;
    private LinearLayout root,body,tools,toolbar;private ImageView preview;
    private TextView timeLabel,trimLabel;private SeekBar timeline;private Wave wave;private short[] waveform;
    private long cursor,zoomStart,zoomEnd,marked=-1,playStarted,playCursor;private int nativeFps=30,tab;
    private boolean updating;private Bitmap displayed;private Button play,undoButton,redoButton;private MediaPlayer previewAudio;
    private StudioRenderer.Result rendered;private String viewingPack;
    private Dialog progress;private TextView progressLabel;
    @Override public void onCreate(Bundle b){
        android.content.SharedPreferences prefs=getSharedPreferences("preferences",MODE_PRIVATE);
        dark=Appearance.dark(prefs.getString("theme",Appearance.SYSTEM),(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        setTheme(getResources().getIdentifier(dark?"MemePulseDarkTheme":"MemePulseLightTheme","style",getPackageName()));
        super.onCreate(b);store=StudioStore.get(this);reduceMotion=prefs.getBoolean("reduce_motion",false);
        bg=dark?0xff242424:0xfff6f5f4;surface=dark?0xff303030:0xffffffff;subtle=dark?0xff3b3b3b:0xffeeedeb;ink=dark?0xfff4f4f4:0xff242424;muted=dark?0xffbbbbbb:0xff686868;border=dark?0xff484848:0xffdfdedc;
        accent=Appearance.accent(prefs.getString("accent",Appearance.DEFAULT_ACCENT)).color(dark);accentInk=Appearance.accentInk(dark);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(b!=null){String id=b.getString("project");if(id!=null)for(StudioProject p:store.projects())if(p.id.equals(id)){project=p;cursor=b.getLong("cursor",p.start);zoomStart=0;zoomEnd=p.length;tab=b.getInt("tab");break;}}
        if(project!=null){editor();loadWave();}else library();
    }
    @Override protected void onSaveInstanceState(Bundle b){if(project!=null){save();b.putString("project",project.id);b.putLong("cursor",cursor);b.putInt("tab",tab);}super.onSaveInstanceState(b);}
    @Override protected void onPause(){stopPlayback();super.onPause();}
    @Override protected void onDestroy(){generation++;stopPlayback();if(work!=null)work.cancel(true);if(previewTask!=null)previewTask.cancel(true);jobs.shutdownNow();previews.shutdownNow();inspection.shutdownNow();handler.removeCallbacksAndMessages(null);displayed=null;super.onDestroy();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout col(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    GradientDrawable shape(int color,int radius,int outline){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(outline!=0)d.setStroke(dp(1),outline);return d;}
    TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));t.setIncludeFontPadding(false);return t;}
    void space(LinearLayout l,int d){l.addView(new Space(this),new LinearLayout.LayoutParams(1,dp(d)));}
    void hgap(LinearLayout l,int d){l.addView(new Space(this),new LinearLayout.LayoutParams(dp(d),1));}
    Button button(String name,boolean primary,Runnable action){Button b=new Button(this);b.setText(name);b.setTextSize(14);b.setAllCaps(false);b.setTypeface(Typeface.create("sans-serif-medium",0));b.setTextColor(primary?accentInk:ink);b.setMinimumWidth(0);b.setMinWidth(0);b.setMinimumHeight(dp(48));b.setPadding(dp(10),dp(9),dp(10),dp(9));b.setStateListAnimator(null);b.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x22ffffff:0x20000000),shape(primary?accent:subtle,12,0),null));b.setOnClickListener(v->action.run());Motion.press(b,reduceMotion,.98f);return b;}
    void add(LinearLayout l,Button b){l.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    void side(LinearLayout l,Button b){if(l.getChildCount()>0)hgap(l,6);l.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
    void title(LinearLayout l,String a,String b){l.addView(label(a,18,ink,true));if(!b.isEmpty()){space(l,4);l.addView(label(b,13,muted,false));}space(l,12);}
    LinearLayout card(LinearLayout l){LinearLayout c=col();c.setPadding(dp(14),dp(14),dp(14),dp(14));c.setBackground(shape(surface,16,border));l.addView(c,new LinearLayout.LayoutParams(-1,-2));space(l,12);return c;}
    void page(String title,String action,Runnable click){
        root=col();root.setBackgroundColor(bg);toolbar=row();toolbar.setPadding(dp(12),dp(8),dp(12),dp(8));
        toolbar.addView(button("‹",false,this::onBackPressed),new LinearLayout.LayoutParams(dp(48),-2));hgap(toolbar,12);
        toolbar.addView(label(title,20,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        if(action!=null)toolbar.addView(button(action,true,click));root.addView(toolbar);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);body=col();body.setPadding(dp(16),dp(12),dp(16),dp(24));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void alert(String title,String s){new AlertDialog.Builder(this).setTitle(title).setMessage(s).setPositiveButton("Entendido",null).show();}
    interface StringAction{void run(String s);}
    void ask(String title,String initial,int max,StringAction action){EditText e=new EditText(this);e.setSingleLine();e.setText(initial);e.setSelectAllOnFocus(true);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});new AlertDialog.Builder(this).setTitle(title).setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{String value=e.getText().toString().trim();if(!value.isEmpty())action.run(value);}).show();}
    void picker(int req,String mime){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,req);}catch(Exception e){toast("No se pudo abrir el selector");}}
    void library(){
        stopPlayback();generation++;if(previewTask!=null)previewTask.cancel(true);rendered=null;project=null;viewingPack=null;page("Studio","Nuevo",()->picker(PICK_VIDEO,"video/*"));
        title(body,"Crea tus propios stickers","Importa un video y edítalo en tu teléfono.");
        add(body,button("＋ Importar video",true,()->picker(PICK_VIDEO,"video/*")));space(body,20);
        title(body,"Mis proyectos","Los originales no se modifican.");
        List<StudioProject> projects=store.projects();if(projects.isEmpty())card(body).addView(label("Aún no tienes proyectos.",14,muted,false));
        for(StudioProject p:projects){LinearLayout c=card(body);title(c,p.name,format(p.end-p.start)+" · "+(p.fill?"Rellenar":"Ajustar"));LinearLayout r=row();side(r,button("Editar",true,()->open(p)));side(r,button("Eliminar",false,()->new AlertDialog.Builder(this).setTitle("Eliminar proyecto").setMessage("Los stickers ya exportados se conservarán.").setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(d,w)->{store.deleteProject(p);library();}).show()));c.addView(r);}
        space(body,8);title(body,"Mis paquetes","Privados; no se sincronizan con GitHub.");add(body,button("＋ Crear paquete",false,()->createPack(id->library())));space(body,12);
        for(PackProvider.Pack p:store.packs()){LinearLayout c=card(body);title(c,p.name,p.stickers.size()+" de 30 stickers · "+(p.ready()?"Listo para WhatsApp":"Necesita al menos 3"));add(c,button("Ver paquete",false,()->packPage(p.id)));}
    }
    void createPack(StringAction action){ask("Nombre del paquete","",80,n->{try{action.run(store.create(n));}catch(Exception e){alert("No se pudo crear",e.getMessage());}});}
    void packPage(String id){
        stopPlayback();generation++;rendered=null;project=null;viewingPack=id;PackProvider.Pack p=store.find(id);if(p==null){library();return;}
        page(p.name,"Renombrar",()->ask("Nombre del paquete",p.name,80,n->{try{store.rename(id,n);packPage(id);}catch(Exception e){toast(e.getMessage());}}));
        title(body,p.stickers.size()+" stickers",p.ready()?"Gestiona la importación en WhatsApp.":"Necesitas al menos 3 stickers del mismo tipo.");
        add(body,button("Añadir / Gestionar en WhatsApp",true,()->whatsapp(p)));body.getChildAt(body.getChildCount()-1).setEnabled(p.ready());space(body,8);
        add(body,button("Crear otro sticker",false,()->picker(PICK_VIDEO,"video/*")));space(body,16);
        for(int j=0;j<p.stickers.size();j++){PackProvider.Sticker s=p.stickers.get(j);LinearLayout c=card(body);LinearLayout r=row();ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            try{image.setImageBitmap(BitmapFactory.decodeFile(store.asset(id,s.image).getAbsolutePath()));}catch(Exception ignored){}r.addView(image,new LinearLayout.LayoutParams(dp(72),dp(72)));hgap(r,12);
            LinearLayout labels=col();labels.addView(label("Sticker "+(j+1),16,ink,true));space(labels,4);labels.addView(label(s.sound.isEmpty()?"Sin audio":"Con audio",13,muted,false));r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
            LinearLayout actions=row();side(actions,button("Reproducir",false,()->{try{showAsset(store.asset(id,s.image),s.sound.isEmpty()?null:store.asset(id,s.sound));}catch(Exception e){toast(e.getMessage());}}));
            side(actions,button("Quitar",false,()->new AlertDialog.Builder(this).setTitle("Quitar sticker").setMessage("Se actualizará este paquete local.").setNegativeButton("Cancelar",null).setPositiveButton("Quitar",(d,w)->{try{store.remove(id,s.image);packPage(id);}catch(Exception e){toast(e.getMessage());}}).show()));c.addView(actions);
        }
    }
    void whatsapp(PackProvider.Pack p){
        java.util.List<String> choices=new ArrayList<>(),pkgs=new ArrayList<>();for(String pkg:new String[]{WhatsAppBridge.NORMAL,WhatsAppBridge.BUSINESS})if(WhatsAppBridge.installed(this,pkg)){choices.add(WhatsAppBridge.label(pkg));pkgs.add(pkg);}
        if(pkgs.isEmpty()){alert("WhatsApp no encontrado","Instala WhatsApp o WhatsApp Business.");return;}if(pkgs.size()==1)launch(p,pkgs.get(0));else new AlertDialog.Builder(this).setTitle("Elige aplicación").setItems(choices.toArray(new String[0]),(d,i)->launch(p,pkgs.get(i))).show();
    }
    void launch(PackProvider.Pack p,String pkg){try{startActivityForResult(WhatsAppBridge.packDialog(p,pkg),WHATSAPP);}catch(Exception e){alert("No se pudo abrir WhatsApp","Comprueba que esté actualizado.");}}
    void open(StudioProject p){project=p.copy();viewingPack=null;undo.clear();redo.clear();cursor=p.start;zoomStart=0;zoomEnd=p.length;marked=-1;tab=0;waveform=null;editor();loadWave();}
    void save(){if(project!=null)try{store.save(project);}catch(Exception e){toast("No se pudo guardar el proyecto");}}
    void snapshot(){if(project==null)return;stopPlayback();undo.push(project.copy());if(undo.size()>40)undo.removeLast();redo.clear();updateHistory();}
    void change(Runnable action){snapshot();action.run();save();refreshUI();renderTools();requestPreview();}
    void history(boolean backward){Deque<StudioProject> from=backward?undo:redo,to=backward?redo:undo;if(from.isEmpty())return;stopPlayback();to.push(project.copy());project=from.pop();cursor=Math.max(0,Math.min(project.length-1,cursor));save();refreshUI();renderTools();requestPreview();loadWave();}
    void updateHistory(){if(undoButton!=null){undoButton.setEnabled(!undo.isEmpty());redoButton.setEnabled(!redo.isEmpty());undoButton.setAlpha(undo.isEmpty()?.45f:1);redoButton.setAlpha(redo.isEmpty()?.45f:1);}}
    static String format(long ms){return String.format(java.util.Locale.US,"%d:%02d.%03d",ms/60000,(ms/1000)%60,ms%1000);}
    void editor(){
        page("Editor","Exportar",this::export);LinearLayout top=row();projectTitle=label(project.name,17,ink,true);top.addView(projectTitle,new LinearLayout.LayoutParams(0,-2,1));top.addView(button("Renombrar",false,()->ask("Nombre del proyecto",project.name,80,n->change(()->project.name=n))));body.addView(top);space(body,8);
        preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setContentDescription("Vista previa del sticker 512 por 512");preview.setBackground(new Checker());
        int size=dp(Math.max(160,Math.min(320,getResources().getConfiguration().screenWidthDp-40)));LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(size,size);ip.gravity=Gravity.CENTER_HORIZONTAL;body.addView(preview,ip);space(body,8);
        trimLabel=label("",13,muted,true);trimLabel.setGravity(Gravity.CENTER);body.addView(trimLabel);
        LinearLayout framing=row();side(framing,button("Ajustar",!project.fill,()->change(()->project.fill=false)));side(framing,button("Rellenar",project.fill,()->change(()->project.fill=true)));body.addView(framing);frameMode=framing;space(body,4);
        modeLabel=label("",12,muted,false);modeLabel.setGravity(Gravity.CENTER);body.addView(modeLabel);space(body,12);
        LinearLayout controls=row();side(controls,button("‹ Cuadro",false,()->step(-1)));play=button("▶",true,this::togglePlay);side(controls,play);side(controls,button("Cuadro ›",false,()->step(1)));body.addView(controls);space(body,6);
        timeLabel=label("",14,ink,true);body.addView(timeLabel);
        timeline=new SeekBar(this);timeline.setMax(10000);timeline.setProgressTintList(ColorStateList.valueOf(accent));timeline.setThumbTintList(ColorStateList.valueOf(accent));body.addView(timeline);
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){stopPlayback();}public void onStopTrackingTouch(SeekBar s){requestPreview();}public void onProgressChanged(SeekBar s,int v,boolean user){if(user&&!updating){cursor=Math.min(project.length-1,zoomStart+(zoomEnd-zoomStart)*v/10000);refreshUI();requestPreview();}}});
        wave=new Wave();body.addView(wave,new LinearLayout.LayoutParams(-1,dp(38)));space(body,3);
        LinearLayout zoom=row();side(zoom,button("− Zoom",false,()->zoom(2)));side(zoom,button("+ Zoom",false,()->zoom(.5f)));side(zoom,button("Todo",false,()->{zoomStart=0;zoomEnd=project.length;refreshUI();loadThumbs();}));body.addView(zoom);
        strip=row();body.addView(strip,new LinearLayout.LayoutParams(-1,dp(58)));loadThumbs();space(body,10);
        LinearLayout history=row();undoButton=button("↶ Deshacer",false,()->history(true));redoButton=button("↷ Rehacer",false,()->history(false));side(history,undoButton);side(history,redoButton);body.addView(history);space(body,12);
        HorizontalScrollView tabs=new HorizontalScrollView(this);tabs.setHorizontalScrollBarEnabled(false);tabRow=row();tabs.addView(tabRow);body.addView(tabs);tools=col();space(body,8);body.addView(tools);renderTools();refreshUI();requestPreview();
    }
    LinearLayout frameMode,tabRow,strip;TextView modeLabel;
    void refreshUI(){if(project==null||timeline==null)return;if(projectTitle!=null)projectTitle.setText(project.name);updating=true;int percent=(int)(10000*Math.max(0,Math.min(zoomEnd-zoomStart,cursor-zoomStart))/Math.max(1,zoomEnd-zoomStart));timeline.setProgress(percent);updating=false;
        timeLabel.setText(format(cursor)+" / "+format(project.length));trimLabel.setText(format(project.start)+" – "+format(project.end)+" · "+String.format(Locale.US,"%.2f s",project.duration()/1000f)+(project.duration()>10000?" · excede 10 s":""));trimLabel.setTextColor(project.duration()>10000?0xffd46b5f:muted);
        modeLabel.setText(project.fill?"Rellenar · recorta los bordes sobrantes":"Ajustar · conserva la imagen completa");Button a=(Button)frameMode.getChildAt(0),b=(Button)frameMode.getChildAt(2);for(Button v:new Button[]{a,b}){boolean sel=v==b?project.fill:!project.fill;v.setBackground(shape(sel?accent:subtle,12,0));v.setTextColor(sel?accentInk:ink);v.setSelected(sel);v.setContentDescription(v.getText()+(sel?", seleccionado":""));}if(wave!=null)wave.invalidate();updateHistory();}
    void step(int dir){stopPlayback();cursor=Math.max(0,Math.min(project.length-1,cursor+dir*Math.max(1,Math.round(1000f/nativeFps))));if(cursor<zoomStart||cursor>zoomEnd){zoomStart=0;zoomEnd=project.length;loadThumbs();}refreshUI();requestPreview();}
    void zoom(float factor){long window=Math.min(project.length,Math.max(500,(long)((zoomEnd-zoomStart)*factor)));zoomStart=Math.max(0,Math.min(project.length-window,cursor-window/2));zoomEnd=zoomStart+window;refreshUI();loadThumbs();}
    void loadThumbs(){
        if(strip==null||project==null)return;strip.removeAllViews();final String id=project.id,source=project.source;final long start=zoomStart,end=zoomEnd;
        for(int i=0;i<6;i++){final long t=Math.min(project.length-1,start+(end-start)*i/5);ImageView v=new ImageView(this);v.setScaleType(ImageView.ScaleType.CENTER_CROP);v.setBackground(shape(subtle,6,0));v.setContentDescription("Ir a "+format(t));if(i>0)hgap(strip,3);strip.addView(v,new LinearLayout.LayoutParams(0,-1,1));v.setOnClickListener(w->{stopPlayback();cursor=t;refreshUI();requestPreview();});}
        inspection.submit(()->{try(StudioRenderer rr=new StudioRenderer(store.source(source))){nativeFps=rr.nativeFps;for(int i=0;i<6;i++){final int k=i;Bitmap b=rr.sourceFrame(start+(end-start)*i/5,160);handler.post(()->{if(project!=null&&id.equals(project.id)&&start==zoomStart&&end==zoomEnd&&strip!=null&&strip.getChildCount()==11)((ImageView)strip.getChildAt(k*2)).setImageBitmap(b);else b.recycle();});}}catch(Exception ignored){}});
    }
    void requestPreview(){
        if(project==null||preview==null)return;if(previewTask!=null&&!previewTask.isDone()&&playing)return;
        final int g=++generation;final StudioProject p=project.copy();final long t=cursor;
        if(previewTask!=null)previewTask.cancel(true);
        previewTask=previews.submit(()->{try(StudioRenderer rr=new StudioRenderer(store.source(p.source))){Bitmap b=rr.render(p,t,512);handler.post(()->{if(g!=generation||project==null||!p.id.equals(project.id)||isDestroyed()){b.recycle();return;}displayed=b;preview.setImageBitmap(b);});}catch(Exception ignored){if(g==generation&&!playing)handler.post(()->{if(g==generation&&project!=null)toast("No se pudo leer este fotograma.");});}});
    }
    void togglePlay(){if(playing){stopPlayback();return;}if(cursor<project.start||cursor>=project.end-1)cursor=project.start;playing=true;playStarted=SystemClock.uptimeMillis();playCursor=cursor;play.setText("Ⅱ");startPreviewAudio();handler.post(tick);}
    final Runnable tick=new Runnable(){public void run(){if(!playing||project==null)return;cursor=playCursor+(long)((SystemClock.uptimeMillis()-playStarted)*project.speed);if(cursor>=project.end){cursor=project.start;stopPlayback();refreshUI();requestPreview();return;}refreshUI();requestPreview();handler.postDelayed(this,100);}};
    void startPreviewAudio(){if(project.mute)return;try{MediaPlayer p=new MediaPlayer();previewAudio=p;p.setDataSource(store.source(project.audio.isEmpty()?project.source:project.audio).getAbsolutePath());p.setVolume(project.volume/100f,project.volume/100f);p.setOnPreparedListener(m->{if(!playing||previewAudio!=p)return;try{int pos=(int)(project.audio.isEmpty()?cursor:project.audioStart+cursor-project.start);m.seekTo(pos);m.setPlaybackParams(new PlaybackParams().setSpeed(project.speed).setPitch(project.speed));m.start();}catch(Exception ignored){}});p.prepareAsync();}catch(Exception ignored){}}
    void stopPlayback(){playing=false;handler.removeCallbacks(tick);if(play!=null)play.setText("▶");if(previewAudio!=null){try{previewAudio.release();}catch(Exception ignored){}previewAudio=null;}}
    void loadWave(){if(project==null)return;final StudioProject p=project.copy();waveform=null;inspection.submit(()->{try{long start=p.audio.isEmpty()?p.start:p.audioStart;short[] pcm=StudioAudio.decode(store.source(p.audio.isEmpty()?p.source:p.audio),start,start+Math.min(20000,p.end-p.start));handler.post(()->{if(project!=null&&project.id.equals(p.id)&&project.start==p.start&&project.end==p.end&&project.audio.equals(p.audio)&&project.audioStart==p.audioStart){waveform=pcm;if(wave!=null)wave.invalidate();}});}catch(Exception ignored){}});}
    final class Wave extends View{Paint paint=new Paint(3);Wave(){super(StudioActivity.this);setContentDescription("Forma de onda del intervalo de audio");}protected void onDraw(Canvas c){paint.setColor(subtle);c.drawRoundRect(0,0,getWidth(),getHeight(),dp(8),dp(8),paint);paint.setColor(accent);float mid=getHeight()/2f;if(waveform==null){paint.setColor(muted);paint.setTextSize(dp(11));c.drawText("Forma de onda del audio",dp(8),mid+dp(4),paint);return;}int cols=Math.max(1,getWidth()/dp(3));for(int i=0;i<cols;i++){int peak=0;for(int j=i*waveform.length/cols;j<(i+1)*waveform.length/cols;j++)peak=Math.max(peak,Math.abs((int)waveform[j]));float h=Math.max(1,mid*peak/32768);float x=(i+.5f)*getWidth()/cols;c.drawLine(x,mid-h,x,mid+h,paint);}}}
    final class Checker extends Drawable{Paint paint=new Paint();public void draw(Canvas c){int tile=dp(12);Rect r=getBounds();for(int y=r.top;y<r.bottom;y+=tile)for(int x=r.left;x<r.right;x+=tile){paint.setColor(((x/tile+y/tile)&1)==0?(dark?0xff313131:0xffececec):(dark?0xff414141:0xffd4d4d4));c.drawRect(x,y,Math.min(x+tile,r.right),Math.min(y+tile,r.bottom),paint);}}public void setAlpha(int a){}public void setColorFilter(ColorFilter cf){}public int getOpacity(){return PixelFormat.OPAQUE;}}
    interface IntAction{void apply(int value);}
    void slider(LinearLayout c,String label,int value,int max,IntAction action){TextView tv=this.label(label+" · "+value,14,ink,true);c.addView(tv);SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(value);s.setProgressTintList(ColorStateList.valueOf(accent));s.setThumbTintList(ColorStateList.valueOf(accent));c.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){boolean touched;public void onStartTrackingTouch(SeekBar b){snapshot();touched=true;}public void onProgressChanged(SeekBar b,int p,boolean user){if(user){if(!touched){snapshot();touched=true;}action.apply(p);tv.setText(label+" · "+p);refreshUI();requestPreview();}}public void onStopTrackingTouch(SeekBar b){touched=false;save();requestPreview();handler.post(()->{if(project!=null&&tab==1)renderTools();});}});}
    void toggle(LinearLayout c,String text,boolean checked,java.util.function.Consumer<Boolean> action){Switch s=new Switch(this);s.setText(text);s.setTextColor(ink);s.setChecked(checked);s.setMinimumHeight(dp(48));s.setThumbTintList(ColorStateList.valueOf(accent));s.setOnCheckedChangeListener((v,b)->change(()->action.accept(b)));c.addView(s);}
    void renderTools(){
        if(project==null||tools==null)return;tabRow.removeAllViews();String[] titles={"Tiempo","Encuadre","Fotogramas","Audio","Texto"};for(int i=0;i<titles.length;i++){final int t=i;Button b=button(titles[i],tab==i,()->{tab=t;renderTools();});if(i>0)hgap(tabRow,6);tabRow.addView(b);}
        tools.removeAllViews();LinearLayout c=card(tools);
        switch(tab){
        case 0:
            title(c,"Recortar y dividir","Mueve el cursor y marca los límites del clip. Puedes trabajar con videos largos.");
            add(c,button("Inicio = cursor ("+format(project.start)+")",false,()->{if(cursor<project.end-99){change(()->project.start=cursor);loadWave();}else toast("El inicio debe preceder al final.");}));space(c,6);
            add(c,button("Final = cursor ("+format(project.end)+")",false,()->{if(cursor>project.start+99){change(()->project.end=Math.min(project.length,cursor+1));loadWave();}else toast("El final debe seguir al inicio.");}));space(c,6);
            add(c,button("Dividir en dos proyectos",false,this::split));space(c,12);
            c.addView(label("Velocidad · "+project.speed+"×",14,ink,true));LinearLayout speed=row();for(float v:new float[]{.5f,1f,1.5f,2f})side(speed,button(v+"×",project.speed==v,()->change(()->project.speed=v)));c.addView(speed);space(c,8);
            c.addView(label("Fotogramas por segundo",14,ink,true));LinearLayout r=row();for(int v:new int[]{8,12,15,24})side(r,button(""+v,project.fps==v,()->change(()->project.fps=v)));c.addView(r);break;
        case 1:
            title(c,"Recorte libre","Quita franjas ajustando cada lado en porcentaje. Rellenar recorta para ocupar el cuadrado; Ajustar conserva todo lo que queda.");
            slider(c,"Superior %",project.top,100-project.bottom-5,v->project.top=Math.min(v,95-project.bottom));slider(c,"Inferior %",project.bottom,100-project.top-5,v->project.bottom=Math.min(v,95-project.top));
            slider(c,"Izquierda %",project.left,100-project.right-5,v->project.left=Math.min(v,95-project.right));slider(c,"Derecha %",project.right,100-project.left-5,v->project.right=Math.min(v,95-project.left));
            if(project.fill){slider(c,"Posición horizontal %",Math.round(project.anchorX*100),100,v->project.anchorX=v/100f);slider(c,"Posición vertical %",Math.round(project.anchorY*100),100,v->project.anchorY=v/100f);}
            add(c,button("Restablecer encuadre",false,()->change(()->{project.top=project.bottom=project.left=project.right=0;project.anchorX=project.anchorY=.5f;})));break;
        case 2:
            title(c,"Editar fotogramas","Usa los botones Cuadro anterior/siguiente para elegir con precisión. Los cambios se aplican a la exportación.");
            add(c,button("Quitar fade hasta el cursor",true,()->{if(cursor>project.start&&cursor<project.end)change(()->{project.freezeEnd=cursor;project.freezeFrame=cursor;});else toast("Selecciona un fotograma normal después del fade.");}));space(c,6);
            add(c,button("Marcar fotograma de destino",false,()->{marked=cursor;renderTools();toast("Fotograma marcado: "+format(marked));}));space(c,6);
            add(c,button(marked<0?"Reemplazar fotograma (marca primero)":"Reemplazar "+format(marked)+" por el cursor",false,()->{if(marked>=0){change(()->project.replace.put(marked,cursor));marked=-1;renderTools();}}));space(c,6);
            add(c,button("Eliminar fotograma actual",false,()->change(()->project.deleted.add(cursor))));space(c,6);c.addView(label(project.deleted.size()+" eliminados · "+project.replace.size()+" reemplazados"+(project.freezeEnd>=0?" · fade corregido":""),13,muted,false));space(c,6);
            add(c,button("Restablecer fotogramas",false,()->change(()->{project.deleted.clear();project.replace.clear();project.freezeEnd=project.freezeFrame=-1;})));break;
        case 3:
            title(c,"Sonido","El audio se exporta separado de la animación. Android 10+ para Opus.");
            toggle(c,"Silenciar",project.mute,v->project.mute=v);toggle(c,"Normalizar volumen",project.normalize,v->project.normalize=v);slider(c,"Volumen %",project.volume,200,v->project.volume=v);
            add(c,button(project.audio.isEmpty()?"Reemplazar audio":"Cambiar audio de reemplazo",false,()->picker(PICK_AUDIO,"audio/*")));space(c,6);
            if(!project.audio.isEmpty()){add(c,button("Desplazar inicio de audio +0.1 s",false,()->{change(()->project.audioStart+=100);loadWave();}));space(c,6);add(c,button("Desplazar inicio de audio −0.1 s",false,()->{change(()->project.audioStart=Math.max(0,project.audioStart-100));loadWave();}));space(c,6);c.addView(label("Inicio: "+format(project.audioStart),13,muted,false));add(c,button("Volver al audio del video",false,()->{change(()->{project.audio="";project.audioStart=0;});loadWave();}));}break;
        case 4:
            title(c,"Texto","Agrega texto en el sticker. Se exporta con la imagen.");
            c.addView(label(project.text.isEmpty()?"Sin texto":project.text,16,ink,true));space(c,8);
            add(c,button("Editar texto",false,()->ask("Texto del sticker",project.text,160,n->change(()->project.text=n))));space(c,6);add(c,button("Quitar texto",false,()->change(()->project.text="")));break;
        }
    }
    void split(){if(cursor<=project.start+99||cursor>=project.end-99){toast("Elige un punto dentro del clip.");return;}try{StudioProject second=project.copy();second.id=StudioStore.token();second.start=cursor;second.name=project.name+" · 2";store.save(second);change(()->{project.end=cursor;project.name=project.name+" · 1";});toast("Segundo proyecto guardado en Studio.");}catch(Exception e){alert("No se pudo dividir",e.getMessage());}}
    void startProgress(String message){operation++;busy=true;progress=new Dialog(this);LinearLayout c=col();c.setPadding(dp(22),dp(22),dp(22),dp(22));c.setBackground(shape(surface,20,0));ProgressBar indicator=new ProgressBar(this);c.addView(indicator,new LinearLayout.LayoutParams(-1,dp(40)));space(c,12);progressLabel=label(message,16,ink,true);c.addView(progressLabel);space(c,12);add(c,button("Cancelar",false,()->{operation++;if(work!=null)work.cancel(true);finishProgress();}));progress.setContentView(c);progress.setCancelable(false);progress.show();if(progress.getWindow()!=null){progress.getWindow().setBackgroundDrawableResource(android.R.color.transparent);progress.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels-dp(48),-2);}}
    void finishProgress(){busy=false;if(progress!=null){progress.dismiss();progress=null;}progressLabel=null;}
    void export(){
        if(busy||project==null)return;stopPlayback();if(project.duration()>10000||project.duration()<100){alert("Duración del sticker","El intervalo resultante debe durar de 0.1 a 10 segundos. Ajusta el inicio, el final o la velocidad.");return;}
        StudioProject p=project.copy();startProgress("Optimizando sticker…");final int op=operation;work=jobs.submit(()->{try(StudioRenderer r=new StudioRenderer(store.source(p.source))){StudioRenderer.Result result=r.export(store,p,msg->handler.post(()->{if(op==operation&&progressLabel!=null)progressLabel.setText(msg);}));handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();rendered=result;outputDialog();});}catch(Exception e){handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();alert("No se pudo exportar",e.getMessage()==null?"Formato no compatible.":e.getMessage());});}});
    }
    void outputDialog(){
        StudioRenderer.Result result=rendered;if(result==null||project==null)return;new AlertDialog.Builder(this).setTitle("Sticker listo").setMessage("512 × 512 · "+result.image.length/1000+" KB · "+result.fps+" fps · "+format(result.duration)+(result.sound==null?"\nSin audio":"\nAudio: "+result.sound.length/1000+" KB")).setNegativeButton("Cerrar",null).setNeutralButton("Vista previa",(d,w)->{try{File i=File.createTempFile("studio-preview-",".webp",getCacheDir());StudioStore.write(i,result.image);File a=null;if(result.sound!=null){a=File.createTempFile("studio-preview-",".opus",getCacheDir());StudioStore.write(a,result.sound);}showAsset(i,a);}catch(Exception e){toast(e.getMessage());}}).setPositiveButton("Guardar en paquete",(d,w)->choosePack()).show();
    }
    void choosePack(){List<PackProvider.Pack> packs=store.packs();List<String> labels=new ArrayList<>(),ids=new ArrayList<>();for(PackProvider.Pack p:packs)if(p.stickers.size()<30){labels.add(p.name+" ("+p.stickers.size()+"/30)");ids.add(p.id);}labels.add("＋ Nuevo paquete");new AlertDialog.Builder(this).setTitle("Guardar en paquete local").setItems(labels.toArray(new String[0]),(d,i)->{if(i==ids.size())createPack(this::saveResult);else saveResult(ids.get(i));}).show();}
    void saveResult(String id){ask("Emoji del sticker","🙂",12,emoji->{try{store.add(id,rendered.image,rendered.sound,emoji,project.name);rendered=null;toast("Sticker guardado");new AlertDialog.Builder(this).setTitle("Sticker guardado").setMessage("Puedes seguir editando este proyecto o abrir el paquete.").setNegativeButton("Seguir editando",null).setPositiveButton("Ver paquete",(d,w)->packPage(id)).show();}catch(Exception e){alert("No se pudo guardar",e.getMessage());}});}
    void showAsset(File image,File sound)throws Exception{
        Dialog d=new Dialog(this);LinearLayout c=col();c.setPadding(dp(16),dp(16),dp(16),dp(16));c.setBackground(shape(surface,20,0));ImageView v=new ImageView(this);v.setBackground(new Checker());v.setScaleType(ImageView.ScaleType.FIT_CENTER);c.addView(v,new LinearLayout.LayoutParams(-1,dp(280)));Drawable drawable=Build.VERSION.SDK_INT>=28?ImageDecoder.decodeDrawable(ImageDecoder.createSource(image)):new BitmapDrawable(getResources(),BitmapFactory.decodeFile(image.getAbsolutePath()));v.setImageDrawable(drawable);
        MediaPlayer m=sound==null?null:new MediaPlayer();if(m!=null){m.setDataSource(sound.getAbsolutePath());m.prepare();}
        Runnable play=()->{if(drawable instanceof Animatable){((Animatable)drawable).stop();((Animatable)drawable).start();}if(m!=null){m.seekTo(0);m.start();}};
        space(c,12);add(c,button("Repetir",true,play));space(c,6);add(c,button("Cerrar",false,d::dismiss));d.setContentView(c);d.setOnDismissListener(x->{if(drawable instanceof Animatable)((Animatable)drawable).stop();if(m!=null)m.release();if(image.getName().startsWith("studio-preview-")){image.delete();if(sound!=null)sound.delete();}if(rendered!=null&&project!=null)outputDialog();});d.show();if(d.getWindow()!=null){d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);d.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels-dp(32),-2);}play.run();
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==WHATSAPP){if(data!=null&&data.getStringExtra("validation_error")!=null)alert("Aviso de WhatsApp",data.getStringExtra("validation_error"));return;}
        if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();startProgress("Importando archivo…");final int op=operation;
        work=jobs.submit(()->{String name=null;try{name=store.importFile(uri);final String source=name;if(req==PICK_VIDEO){StudioProject p=new StudioProject();p.source=source;try(StudioRenderer r=new StudioRenderer(store.source(source))){p.length=r.duration;p.end=Math.min(10000,p.length);}String path=uri.getLastPathSegment();if(path!=null){int slash=path.lastIndexOf('/');p.name=path.substring(slash+1).replaceFirst("\\.[^.]+$","");if(p.name.length()>60)p.name=p.name.substring(0,60);}store.save(p);handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();open(p);});}else{handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();if(project!=null){change(()->{project.audio=source;project.audioStart=0;project.mute=false;});loadWave();}});}}catch(Exception e){if(name!=null)try{store.source(name).delete();}catch(Exception ignored){}handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();alert("No se pudo importar",e.getMessage());});}});
    }
    @Override public void onBackPressed(){if(busy){toast("Cancela o espera a que termine la operación.");return;}if(project!=null){save();library();}else if(viewingPack!=null)library();else super.onBackPressed();}
}
