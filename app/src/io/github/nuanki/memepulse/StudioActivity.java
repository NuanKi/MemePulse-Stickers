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
    private final ExecutorService jobs=Executors.newSingleThreadExecutor(), previews=Executors.newSingleThreadExecutor(), inspection=Executors.newFixedThreadPool(2), estimates=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Future<?> work;
    private ExportOptions activeOptions;private StudioRenderer.Candidate checkedCandidate;private String checkedKey="";
    private int operation; private TextView projectTitle; private int bg,surface,subtle,ink,muted,accent,accentInk,accentForeground,border;private boolean dark,busy,playing,reduceMotion;
    private LinearLayout root,body,tools,toolbar;
    private TextView timeLabel,trimLabel,previewFromLabel;
    private long cursor,marked=-1,previewFrom=-1;private int nativeFps=30,tab;
    private ImageButton play,undoButton,redoButton;private MediaPlayer previewAudio;
    private StudioRenderer.Result rendered;private String viewingPack;
    private Dialog progress;private TextView progressLabel;private ProgressBar progressBar;
    @Override protected void attachBaseContext(android.content.Context base){
        super.attachBaseContext(LocaleSettings.wrap(base));
    }
    private String s(int id){return getString(id);}

    @Override public void onCreate(Bundle b){
        android.content.SharedPreferences prefs=getSharedPreferences("preferences",MODE_PRIVATE);
        dark=Appearance.dark(prefs.getString("theme",Appearance.SYSTEM),(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        setTheme(getResources().getIdentifier(dark?"MemePulseDarkTheme":"MemePulseLightTheme","style",getPackageName()));
        getTheme().applyStyle(AppearanceTheme.overlay(this,prefs.getString("accent",Appearance.DEFAULT_ACCENT),dark),true);
        super.onCreate(b);store=StudioStore.get(this);reduceMotion=prefs.getBoolean("reduce_motion",false);
        bg=dark?0xff242424:0xfff6f5f4;surface=dark?0xff303030:0xffffffff;subtle=dark?0xff3b3b3b:0xffeeedeb;ink=dark?0xfff4f4f4:0xff242424;muted=dark?0xffbbbbbb:0xff686868;border=dark?0xff484848:0xffdfdedc;
        Appearance.Accent selected=Appearance.accent(prefs.getString("accent",Appearance.DEFAULT_ACCENT));accent=selected.color(dark);accentInk=Appearance.accentInk(dark);accentForeground=selected.foreground(dark);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(b!=null){String id=b.getString("project");if(id!=null)for(StudioProject p:store.projects())if(p.id.equals(id)){project=p;cursor=b.getLong("cursor",p.start);previewFrom=b.getLong("previewFrom",p.start);tab=b.getInt("tab");break;}}
        if(project!=null){editor();loadWave();}else library();
    }
    @Override protected void onSaveInstanceState(Bundle b){if(project!=null){save();b.putString("project",project.id);b.putLong("cursor",cursor);b.putLong("previewFrom",previewFrom);b.putInt("tab",tab);}super.onSaveInstanceState(b);}
    @Override protected void onPause(){stopPlayback();super.onPause();}
    @Override protected void onDestroy(){if(activeOptions!=null)activeOptions.close();estimates.shutdown();releaseVideo();if(work!=null)work.cancel(true);jobs.shutdownNow();previews.shutdownNow();inspection.shutdownNow();handler.removeCallbacksAndMessages(null);super.onDestroy();}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout col(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);v.setBaselineAligned(false);return v;}
    GradientDrawable shape(int color,int radius,int outline){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(outline!=0)d.setStroke(dp(1),outline);return d;}
    TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));t.setIncludeFontPadding(false);return t;}
    void space(LinearLayout l,int d){l.addView(new Space(this),new LinearLayout.LayoutParams(1,dp(d)));}
    void hgap(LinearLayout l,int d){l.addView(new Space(this),new LinearLayout.LayoutParams(dp(d),1));}
    Button button(String name,boolean primary,Runnable action){FaButton b=new FaButton(this);b.setUiLabel(name);b.setTextSize(14);b.setAllCaps(false);b.setGravity(Gravity.CENTER);b.setIncludeFontPadding(false);b.setTypeface(Typeface.create("sans-serif-medium",0));b.setTextColor(primary?accentInk:ink);b.setMinimumWidth(0);b.setMinWidth(0);b.setMinimumHeight(dp(48));b.setPadding(dp(10),dp(9),dp(10),dp(9));b.setStateListAnimator(null);b.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x22ffffff:0x20000000),shape(primary?accent:subtle,12,0),null));b.setOnClickListener(v->action.run());Motion.press(b,reduceMotion,.98f);return b;}
    void add(LinearLayout l,Button b){l.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    void side(LinearLayout l,Button b){if(l.getChildCount()>0)hgap(l,6);l.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
    void title(LinearLayout l,String a,String b){l.addView(label(a,18,ink,true));if(!b.isEmpty()){space(l,4);l.addView(label(b,13,muted,false));}space(l,12);}
    LinearLayout card(LinearLayout l){LinearLayout c=col();c.setPadding(dp(14),dp(14),dp(14),dp(14));c.setBackground(shape(surface,16,border));l.addView(c,new LinearLayout.LayoutParams(-1,-2));space(l,12);return c;}
    void page(String title,String action,Runnable click){
        root=col();root.setBackgroundColor(bg);toolbar=row();toolbar.setPadding(dp(12),dp(8),dp(12),dp(8));
        toolbar.addView(iconButton(FaIcon.BACK,s(R.string.ui_atras),this::onBackPressed),new LinearLayout.LayoutParams(dp(48),dp(48)));hgap(toolbar,12);
        toolbar.addView(label(title,20,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        if(action!=null)toolbar.addView(button(action,true,click));root.addView(toolbar);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);body=col();body.setPadding(dp(16),dp(12),dp(16),dp(24));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
    }
    void toast(String s){Toast.makeText(this,LocaleSettings.diagnostic(this,s),Toast.LENGTH_LONG).show();}
    void alert(String title,String s){new AlertDialog.Builder(this).setTitle(title).setMessage(LocaleSettings.diagnostic(this,s)).setPositiveButton(s(R.string.ui_entendido),null).show();}
    interface StringAction{void run(String s);}
    void ask(String title,String initial,int max,StringAction action){EditText e=new EditText(this);e.setSingleLine();e.setText(initial);e.setSelectAllOnFocus(true);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});new AlertDialog.Builder(this).setTitle(title).setView(e).setNegativeButton(s(R.string.ui_cancelar),null).setPositiveButton(s(R.string.ui_guardar),(d,w)->{String value=e.getText().toString().trim();if(!value.isEmpty())action.run(value);}).show();}
    void picker(int req,String mime){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,req);}catch(Exception e){toast(s(R.string.ui_no_se_pudo_abrir_el_selector));}}
    void library(){
        releaseVideo();rendered=null;project=null;viewingPack=null;page("Studio",s(R.string.ui_nuevo),()->picker(PICK_VIDEO,"video/*"));
        title(body,s(R.string.ui_crea_tus_propios_stickers),s(R.string.ui_importa_un_video_y_editalo_en_tu_telefono));
        add(body,button(s(R.string.ui_importar_video),true,()->picker(PICK_VIDEO,"video/*")));space(body,20);
        title(body,s(R.string.ui_mis_proyectos),s(R.string.ui_los_originales_no_se_modifican));
        List<StudioProject> projects=store.projects();if(projects.isEmpty())card(body).addView(label(s(R.string.ui_aun_no_tienes_proyectos),14,muted,false));
        for(StudioProject p:projects){LinearLayout c=card(body);title(c,p.name,format(p.end-p.start)+" · "+(p.fill?s(R.string.ui_rellenar):s(R.string.ui_ajustar)));LinearLayout r=row();side(r,button(s(R.string.ui_editar),true,()->open(p)));side(r,button(s(R.string.ui_eliminar),false,()->new AlertDialog.Builder(this).setTitle(s(R.string.ui_eliminar_proyecto)).setMessage(s(R.string.ui_los_stickers_ya_exportados_se_conservaran)).setNegativeButton(s(R.string.ui_cancelar),null).setPositiveButton(s(R.string.ui_eliminar),(d,w)->{store.deleteProject(p);library();}).show()));c.addView(r);}
        space(body,8);title(body,s(R.string.ui_mis_paquetes),s(R.string.ui_privados_no_se_sincronizan_con_github));add(body,button(s(R.string.ui_crear_paquete),false,()->createPack(id->library())));space(body,12);
        for(PackProvider.Pack p:store.packs()){LinearLayout c=card(body);title(c,p.name,p.stickers.size()+s(R.string.ui_de_30_stickers)+(p.ready()?s(R.string.ui_listo_para_whatsapp):s(R.string.ui_necesita_al_menos_3)));add(c,button(s(R.string.ui_ver_paquete),false,()->packPage(p.id)));}
    }
    void createPack(StringAction action){ask(s(R.string.ui_nombre_del_paquete),"",80,n->{try{action.run(store.create(n));}catch(Exception e){alert(s(R.string.ui_no_se_pudo_crear),e.getMessage());}});}
    void packPage(String id){
        releaseVideo();rendered=null;project=null;viewingPack=id;PackProvider.Pack p=store.find(id);if(p==null){library();return;}
        page(p.name,s(R.string.ui_renombrar),()->ask(s(R.string.ui_nombre_del_paquete),p.name,80,n->{try{store.rename(id,n);packPage(id);}catch(Exception e){toast(e.getMessage());}}));
        title(body,p.stickers.size()+s(R.string.ui_stickers_2),p.ready()?s(R.string.ui_gestiona_la_importacion_en_whatsapp):s(R.string.ui_necesitas_al_menos_3_stickers_del_mismo_tipo));
        add(body,button(s(R.string.ui_anadir_gestionar_en_whatsapp),true,()->whatsapp(p)));body.getChildAt(body.getChildCount()-1).setEnabled(p.ready());space(body,8);
        add(body,button(s(R.string.ui_crear_otro_sticker),false,()->picker(PICK_VIDEO,"video/*")));space(body,16);
        for(int j=0;j<p.stickers.size();j++){PackProvider.Sticker s=p.stickers.get(j);LinearLayout c=card(body);LinearLayout r=row();ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            try{image.setImageBitmap(BitmapFactory.decodeFile(store.asset(id,s.image).getAbsolutePath()));}catch(Exception ignored){}r.addView(image,new LinearLayout.LayoutParams(dp(72),dp(72)));hgap(r,12);
            LinearLayout labels=col();labels.addView(label(s(R.string.ui_sticker_2)+(j+1),16,ink,true));space(labels,4);labels.addView(label(s.sound.isEmpty()?s(R.string.ui_sin_audio_2):s(R.string.ui_con_audio_3),13,muted,false));r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
            LinearLayout actions=row();side(actions,button(s(R.string.ui_reproducir),false,()->{try{showAsset(store.asset(id,s.image),s.sound.isEmpty()?null:store.asset(id,s.sound));}catch(Exception e){toast(e.getMessage());}}));
            side(actions,button(s(R.string.ui_quitar),false,()->new AlertDialog.Builder(this).setTitle(s(R.string.ui_quitar_sticker)).setMessage(s(R.string.ui_se_actualizara_este_paquete_local)).setNegativeButton(s(R.string.ui_cancelar),null).setPositiveButton(s(R.string.ui_quitar),(d,w)->{try{store.remove(id,s.image);packPage(id);}catch(Exception e){toast(e.getMessage());}}).show()));c.addView(actions);
        }
    }
    void whatsapp(PackProvider.Pack p){
        java.util.List<String> choices=new ArrayList<>(),pkgs=new ArrayList<>();for(String pkg:new String[]{WhatsAppBridge.NORMAL,WhatsAppBridge.BUSINESS})if(WhatsAppBridge.installed(this,pkg)){choices.add(WhatsAppBridge.label(pkg));pkgs.add(pkg);}
        if(pkgs.isEmpty()){alert(s(R.string.ui_whatsapp_no_encontrado),s(R.string.ui_instala_whatsapp_o_whatsapp_business));return;}if(pkgs.size()==1)launch(p,pkgs.get(0));else new AlertDialog.Builder(this).setTitle(s(R.string.ui_elige_aplicacion)).setItems(choices.toArray(new String[0]),(d,i)->launch(p,pkgs.get(i))).show();
    }
    void launch(PackProvider.Pack p,String pkg){try{startActivityForResult(WhatsAppBridge.packDialog(p,pkg),WHATSAPP);}catch(Exception e){alert(s(R.string.ui_no_se_pudo_abrir_whatsapp),s(R.string.ui_comprueba_que_este_actualizado));}}
    void open(StudioProject p){project=p.copy();viewingPack=null;undo.clear();redo.clear();cursor=p.start;previewFrom=p.start;marked=-1;tab=0;editor();loadWave();}
    void save(){if(project!=null)try{store.save(project);}catch(Exception e){toast(s(R.string.ui_no_se_pudo_guardar_el_proyecto));}}
    void snapshot(){if(project==null)return;stopPlayback();undo.push(project.copy());if(undo.size()>40)undo.removeLast();redo.clear();updateHistory();}
    void change(Runnable action){snapshot();action.run();save();refreshUI();renderTools();requestPreview();}
    void history(boolean backward){Deque<StudioProject> from=backward?undo:redo,to=backward?redo:undo;if(from.isEmpty())return;stopPlayback();to.push(project.copy());project=from.pop();cursor=Math.max(0,Math.min(project.length-1,cursor));save();if(editTimeline!=null)editTimeline.reveal(cursor);refreshUI();renderTools();requestPreview();loadWave();}
    void updateHistory(){if(undoButton!=null){undoButton.setEnabled(!undo.isEmpty());redoButton.setEnabled(!redo.isEmpty());undoButton.setAlpha(undo.isEmpty()?.45f:1);redoButton.setAlpha(redo.isEmpty()?.45f:1);}}
    static String format(long ms){return String.format(java.util.Locale.US,"%d:%02d.%03d",ms/60000,(ms/1000)%60,ms%1000);}
    private StudioPreviewView canvasView;
    private StudioTimelineView editTimeline;
    private LinearLayout tabRow;
    private TextView modeLabel;
    private boolean cropMode,videoReady,videoFailed,seeking,seekAfter,pendingPlay;
    private MediaPlayer video;
    private Surface videoSurface;
    private Future<?> thumbTask,waveTask,specialTask;
    private long specialTime=-1,wantedSpecial=-1;
    private String specialId="";
    private int previewEpoch;
    private boolean seekScheduled;
    private final Runnable seekJob=()->{seekScheduled=false;seekVideo(cursor,false);};
    private final Runnable thumbJob=()->loadThumbs();
    private final Runnable waveJob=()->loadWave();
    private long audioLength=60000;
    static String shortTime(long ms){return String.format(Locale.US,"%d:%02d.%02d",ms/60000,(ms/1000)%60,ms%1000/10);}
    Button compact(String text,boolean selected,Runnable action){
        Button b=button(text,selected,action);b.setMinHeight(0);b.setMinimumHeight(0);b.setTextSize(12);b.setPadding(dp(6),0,dp(6),0);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);b.setGravity(Gravity.CENTER);return b;
    }
    ImageButton iconButton(int glyph,String description,Runnable action){
        ImageButton b=new ImageButton(this);
        b.setImageDrawable(new FaIcon(this,glyph,ink,dp(20),getResources().getConfiguration().getLayoutDirection()==View.LAYOUT_DIRECTION_RTL));
        b.setScaleType(ImageView.ScaleType.CENTER);b.setContentDescription(description);b.setMinimumWidth(0);b.setMinimumHeight(0);b.setPadding(0,0,0,0);b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x22ffffff:0x20000000),shape(subtle,10,0),null));b.setOnClickListener(v->action.run());Motion.press(b,reduceMotion,.98f);return b;
    }
    void setPlayIcon(boolean running){
        if(play==null)return;
        play.setImageDrawable(new FaIcon(this,running?FaIcon.PAUSE:FaIcon.PLAY,accentInk,dp(20)));
        play.setContentDescription(running?s(R.string.ui_pausar):s(R.string.ui_reproducir_seleccion));
    }
    void addCompact(LinearLayout row,Button b,float weight){if(row.getChildCount()>0)hgap(row,6);row.addView(b,new LinearLayout.LayoutParams(0,dp(36),weight));}
    void editor(){
        releaseVideo();nativeFps=project.sourceFps;cropMode=tab==1;videoFailed=false;specialTime=wantedSpecial=-1;specialId="";
        root=col();root.setBackgroundColor(bg);root.setPadding(dp(8),0,dp(8),0);
        toolbar=row();toolbar.setPadding(0,dp(4),0,dp(4));
        toolbar.addView(iconButton(FaIcon.BACK,s(R.string.ui_volver_a_studio),this::onBackPressed),new LinearLayout.LayoutParams(dp(42),dp(42)));hgap(toolbar,8);
        LinearLayout name=col();projectTitle=label(project.name,15,ink,true);projectTitle.setSingleLine(true);projectTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.addView(projectTitle);name.addView(label("Studio",10,muted,false));name.setOnClickListener(v->ask(s(R.string.ui_nombre_del_proyecto),project.name,80,n->change(()->project.name=n)));
        toolbar.addView(name,new LinearLayout.LayoutParams(0,-2,1));hgap(toolbar,4);
        undoButton=iconButton(FaIcon.UNDO,s(R.string.ui_deshacer),()->history(true));redoButton=iconButton(FaIcon.REDO,s(R.string.ui_rehacer),()->history(false));
        toolbar.addView(undoButton,new LinearLayout.LayoutParams(dp(42),dp(42)));hgap(toolbar,4);toolbar.addView(redoButton,new LinearLayout.LayoutParams(dp(42),dp(42)));hgap(toolbar,6);
        toolbar.addView(compact(s(R.string.ui_exportar),true,this::export),new LinearLayout.LayoutParams(dp(82),dp(42)));root.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(52)));
        FrameLayout stage=new FrameLayout(this);stage.setBackground(shape(dark?0xff181818:0xff202020,12,0));stage.setClipToOutline(true);
        canvasView=new StudioPreviewView(this,dark?0xff181818:0xff202020,accent,new StudioPreviewView.Listener(){
            public void begin(){snapshot();}
            public void changed(boolean end){if(end)save();refreshUI();}
        });
        stage.addView(canvasView,new FrameLayout.LayoutParams(-1,-1));
        root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout badgeRow=row();badgeRow.setPadding(dp(4),0,dp(4),0);
        modeLabel=label("",11,muted,false);badgeRow.addView(modeLabel,new LinearLayout.LayoutParams(0,-2,1));
        trimLabel=label("",12,ink,true);badgeRow.addView(trimLabel);root.addView(badgeRow,new LinearLayout.LayoutParams(-1,dp(27)));
        LinearLayout transport=row();transport.setPadding(dp(4),0,dp(4),0);LinearLayout times=col();
        timeLabel=label("",12,ink,true);timeLabel.setTypeface(Typeface.MONOSPACE);times.addView(timeLabel);times.addView(label(s(R.string.ui_de_2)+shortTime(project.length),10,muted,false));transport.addView(times,new LinearLayout.LayoutParams(0,-2,1));
        ImageButton prev=iconButton(FaIcon.PREVIOUS_FRAME,s(R.string.ui_fotograma_anterior),()->step(-1));transport.addView(prev,new LinearLayout.LayoutParams(dp(40),dp(40)));hgap(transport,5);
        play=iconButton(FaIcon.PLAY,s(R.string.ui_reproducir_seleccion),this::togglePlay);play.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),shape(accent,10,0),null));setPlayIcon(false);transport.addView(play,new LinearLayout.LayoutParams(dp(48),dp(40)));hgap(transport,5);
        transport.addView(iconButton(FaIcon.NEXT_FRAME,s(R.string.ui_fotograma_siguiente),()->step(1)),new LinearLayout.LayoutParams(dp(40),dp(40)));
        LinearLayout from=col();from.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        TextView fromTitle=label(s(R.string.ui_reproducir_desde),10,muted,false);fromTitle.setGravity(Gravity.END);from.addView(fromTitle,new LinearLayout.LayoutParams(-1,-2));
        previewFromLabel=label("",12,accentForeground,true);previewFromLabel.setGravity(Gravity.END);from.addView(previewFromLabel,new LinearLayout.LayoutParams(-1,-2));
        from.setContentDescription(s(R.string.ui_volver_al_punto_de_inicio_de_previsualizacion));from.setOnClickListener(v->returnToPreviewStart());
        transport.addView(from,new LinearLayout.LayoutParams(0,-2,1));root.addView(transport,new LinearLayout.LayoutParams(-1,dp(44)));
        editTimeline=new StudioTimelineView(this,subtle,ink,muted,accent,accentForeground,new StudioTimelineView.Listener(){
            public void beginTrim(){snapshot();}
            public void trim(long a,long b,boolean end){
                long oldStart=project.start,oldEnd=project.end;project.start=a;project.end=b;
                if(oldStart!=a)cursor=a;else if(oldEnd!=b)cursor=Math.max(a,b-1);previewFrom=clampPreviewStart();refreshUI();requestPreview();
                if(end){save();handler.removeCallbacks(waveJob);handler.postDelayed(waveJob,180);renderTools();}
            }
            public void scrub(long t,boolean end){if(playing)stopPlayback();cursor=t;if(t>=project.start&&t<project.end&&end)previewFrom=t;refreshUI();requestPreview();}
            public void viewportChanged(){handler.removeCallbacks(thumbJob);handler.postDelayed(thumbJob,160);}
        });
        editTimeline.configure(project.length,project.start,project.end,cursor,project.speed);
        root.addView(editTimeline,new LinearLayout.LayoutParams(-1,dp(154)));
        View divider=new View(this);divider.setBackgroundColor(border);root.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        tabRow=row();tabRow.setGravity(Gravity.CENTER);tabRow.setPadding(dp(2),dp(3),dp(2),dp(3));root.addView(tabRow,new LinearLayout.LayoutParams(-1,dp(54)));
        ScrollView inspector=new ScrollView(this);inspector.setFillViewport(true);inspector.setVerticalScrollBarEnabled(false);tools=col();tools.setPadding(dp(4),dp(4),dp(4),dp(4));inspector.addView(tools);
        int h=getResources().getConfiguration().screenHeightDp;
        root.addView(inspector,new LinearLayout.LayoutParams(-1,dp(h<690?116:138)));
        if(getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE){
            root.removeView(stage);root.removeView(badgeRow);root.removeView(transport);root.removeView(editTimeline);root.removeView(divider);root.removeView(tabRow);root.removeView(inspector);
            LinearLayout wide=row();wide.setGravity(Gravity.TOP);LinearLayout left=col(),right=col();
            left.addView(stage,new LinearLayout.LayoutParams(-1,0,1));left.addView(badgeRow,new LinearLayout.LayoutParams(-1,dp(27)));left.addView(transport,new LinearLayout.LayoutParams(-1,dp(42)));
            right.addView(editTimeline,new LinearLayout.LayoutParams(-1,dp(154)));right.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));right.addView(tabRow,new LinearLayout.LayoutParams(-1,dp(54)));right.addView(inspector,new LinearLayout.LayoutParams(-1,0,1));
            wide.addView(left,new LinearLayout.LayoutParams(0,-1,1));hgap(wide,8);wide.addView(right,new LinearLayout.LayoutParams(0,-1,1.2f));root.addView(wide,new LinearLayout.LayoutParams(-1,0,1));
        }
        setContentView(root);
        final StudioPreviewView boundView=canvasView;canvasView.texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
            public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){if(canvasView==boundView)initVideo(t);}
            public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
            public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(canvasView==boundView)detachSurface();return true;}
            public void onSurfaceTextureUpdated(SurfaceTexture t){}
        });
        if(canvasView.texture.isAvailable())initVideo(canvasView.texture.getSurfaceTexture());
        renderTools();refreshUI();loadThumbs();requestPreview();
    }
    void refreshUI(){
        if(project==null||editTimeline==null)return;
        projectTitle.setText(project.name);previewFrom=clampPreviewStart();timeLabel.setText(shortTime(cursor));previewFromLabel.setText(shortTime(previewFrom));editTimeline.previewStart(previewFrom);trimLabel.setText(String.format(Locale.US,"%.2f / 10 s",project.duration()/1000f));
        trimLabel.setTextColor(project.duration()>10000?0xffe4a25e:ink);
        modeLabel.setText(cropMode?s(R.string.ui_recorte_de_origen):(project.fill?s(R.string.ui_512_512_rellenar):s(R.string.ui_512_512_ajustar)));
        editTimeline.update(project.start,project.end,cursor,project.speed);editTimeline.effects(project.freezeEnd,project.deleted,project.replace.keySet(),marked,project.mute);canvasView.update(project,cropMode);updateHistory();
    }
    void step(int dir){stopPlayback();cursor=Math.max(0,Math.min(project.length-1,cursor+dir*Math.max(1,Math.round(1000f/nativeFps))));if(cursor>=project.start&&cursor<project.end)previewFrom=cursor;editTimeline.reveal(cursor);refreshUI();requestPreview();}
    void loadThumbs(){
        if(project==null||editTimeline==null)return;final StudioTimelineView view=editTimeline;final String id=project.id,source=project.source;final long start=view.from(),end=view.to(),len=project.length;
        if(thumbTask!=null)thumbTask.cancel(true);
        thumbTask=inspection.submit(()->{TreeMap<Long,Bitmap> result=new TreeMap<>();try(StudioRenderer r=new StudioRenderer(store.source(source))){
            final int rate=r.nativeFps,w=r.width,h=r.height;
            handler.post(()->{if(project!=null&&id.equals(project.id)&&editTimeline==view){nativeFps=rate;project.sourceFps=rate;canvasView.size(w,h);}});
            for(int i=0;i<12;i++){if(Thread.currentThread().isInterrupted())break;long t=Math.min(len-1,start+(end-start)*i/11);if(!result.containsKey(t))result.put(t,r.sourceFrame(t,140));}
        }catch(Exception ignored){}
        handler.post(()->{if(project!=null&&id.equals(project.id)&&editTimeline==view&&view.from()==start&&view.to()==end&&!isDestroyed())view.thumbnails(result);else for(Bitmap b:result.values())b.recycle();});});
    }
    void initVideo(SurfaceTexture texture){
        if(project==null||video!=null)return;final int epoch=++previewEpoch;
        try{videoSurface=new Surface(texture);MediaPlayer player=new MediaPlayer();video=player;player.setSurface(videoSurface);player.setDataSource(store.source(project.source).getAbsolutePath());
            player.setOnPreparedListener(m->{if(video!=m||epoch!=previewEpoch)return;videoReady=true;videoFailed=false;seekVideo(cursor,false);requestPreview();});
            player.setOnSeekCompleteListener(m->{if(video!=m)return;seeking=false;if(seekAfter){seekAfter=false;seekVideo(cursor,pendingPlay);}else if(pendingPlay&&playing){pendingPlay=false;startVideo();}});
            player.setOnCompletionListener(m->{if(video==m&&project!=null)returnToPreviewStart();});
            player.setOnErrorListener((m,w,e)->{if(video==m){stopPlayback();videoReady=false;videoFailed=true;requestPreview();}return true;});
            player.prepareAsync();
        }catch(Exception e){videoFailed=true;videoReady=false;requestPreview();}
    }
    void seekVideo(long t,boolean startAfter){
        if(!videoReady||video==null||project==null)return;
        if(startAfter)pendingPlay=true;if(seeking){seekAfter=true;return;}
        try{seeking=true;if(Build.VERSION.SDK_INT>=26)video.seekTo(Math.min(project.length-1,t),MediaPlayer.SEEK_CLOSEST);else video.seekTo((int)t);}catch(Exception e){seeking=false;if(startAfter)startVideo();}
    }
    void requestPreview(){
        if(project==null||canvasView==null)return;
        long visual=project.visualTime(cursor);
        if(visual!=cursor||videoFailed){requestSpecial(visual);}
        else{wantedSpecial=-1;canvasView.clearFrame();}
        if(!playing&&!seekScheduled){seekScheduled=true;handler.postDelayed(seekJob,32);}
    }
    void requestSpecial(long t){
        if(project==null)return;if(t==specialTime&&specialId.equals(project.id)){wantedSpecial=t;canvasView.useFrame(true);return;}
        if(wantedSpecial==t)return;wantedSpecial=t;canvasView.clearFrame();
        if(specialTask!=null)specialTask.cancel(true);
        final String id=project.id,src=project.source;final StudioPreviewView view=canvasView;
        specialTask=previews.submit(()->{try(StudioRenderer r=new StudioRenderer(store.source(src))){Bitmap b=r.sourceFrame(t,Math.max(r.width,r.height));
            handler.post(()->{if(project!=null&&project.id.equals(id)&&canvasView==view&&wantedSpecial==t&&!isDestroyed()){specialTime=t;specialId=id;view.frame(b);}else b.recycle();});
        }catch(Exception ignored){}});
    }
    long clampPreviewStart(){return StudioTimelineMath.clamp(previewFrom<0?project.start:previewFrom,project.start,Math.max(project.start,project.end-1));}
    void returnToPreviewStart(){if(project==null)return;stopPlayback();cursor=clampPreviewStart();editTimeline.reveal(cursor);refreshUI();requestPreview();}
    void togglePlay(){
        if(playing){stopPlayback();return;}if(!videoReady){toast(videoFailed?s(R.string.ui_el_video_no_admite_reproduccion_en_este_dispositivo):s(R.string.ui_preparando_video));return;}
        if(cursor<project.start||cursor>=project.end-1)cursor=clampPreviewStart();
        playing=true;setPlayIcon(true);handler.removeCallbacks(seekJob);seekScheduled=false;requestPreview();seekVideo(cursor,true);
    }
    void startVideo(){
        if(!playing||video==null||project==null)return;
        try{float vol=project.mute||!project.audio.isEmpty()?0:Math.min(1,project.volume/100f);video.setVolume(vol,vol);
            video.setPlaybackParams(new PlaybackParams().setSpeed(project.speed).setPitch(project.speed));video.start();startPreviewAudio();handler.removeCallbacks(tick);handler.post(tick);
        }catch(Exception e){stopPlayback();toast(s(R.string.ui_no_se_pudo_reproducir_el_video));}
    }
    final Runnable tick=new Runnable(){public void run(){if(!playing||project==null||!videoReady||video==null)return;try{
        cursor=video.getCurrentPosition();if(cursor>=project.end){returnToPreviewStart();return;}
        editTimeline.follow(cursor);editTimeline.update(project.start,project.end,cursor,project.speed);timeLabel.setText(shortTime(cursor));requestPreview();handler.postDelayed(this,33);
        }catch(Exception e){stopPlayback();}}};
    void startPreviewAudio(){if(project.mute||project.audio.isEmpty())return;try{MediaPlayer p=new MediaPlayer();previewAudio=p;p.setDataSource(store.source(project.audio).getAbsolutePath());p.setVolume(Math.min(1,project.volume/100f),Math.min(1,project.volume/100f));
        p.setOnPreparedListener(m->{if(!playing||previewAudio!=p)return;try{long at=project.audioStart+Math.max(0,cursor-project.start);if(at>=p.getDuration())return;p.seekTo((int)at);p.setPlaybackParams(new PlaybackParams().setSpeed(project.speed).setPitch(project.speed));p.start();}catch(Exception ignored){}});p.prepareAsync();}catch(Exception ignored){}}
    void stopPlayback(){
        playing=false;pendingPlay=false;handler.removeCallbacks(tick);if(play!=null){setPlayIcon(false);}
        if(videoReady&&video!=null)try{video.pause();}catch(Exception ignored){}
        if(previewAudio!=null){try{previewAudio.release();}catch(Exception ignored){}previewAudio=null;}
    }
    void detachSurface(){
        stopPlayback();previewEpoch++;videoReady=false;seeking=false;seekAfter=false;handler.removeCallbacks(seekJob);seekScheduled=false;
        if(video!=null){try{video.release();}catch(Exception ignored){}video=null;}if(videoSurface!=null){videoSurface.release();videoSurface=null;}
    }
    void releaseVideo(){
        detachSurface();handler.removeCallbacks(thumbJob);handler.removeCallbacks(waveJob);
        if(thumbTask!=null)thumbTask.cancel(true);if(waveTask!=null)waveTask.cancel(true);if(specialTask!=null)specialTask.cancel(true);
        if(editTimeline!=null)editTimeline.clear();if(canvasView!=null)canvasView.dispose();wantedSpecial=specialTime=-1;
    }
    void loadWave(){
        if(project==null||editTimeline==null)return;final StudioProject p=project.copy();final StudioTimelineView view=editTimeline;view.waveform(new float[0],0,0);
        if(waveTask!=null)waveTask.cancel(true);
        waveTask=inspection.submit(()->{try{
            long start=p.audio.isEmpty()?p.start:p.audioStart,window=Math.min(20000,p.end-p.start);
            File file=store.source(p.audio.isEmpty()?p.source:p.audio);
            long len=60000;android.media.MediaMetadataRetriever rr=new android.media.MediaMetadataRetriever();try{rr.setDataSource(file.getAbsolutePath());len=Long.parseLong(rr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));}finally{try{rr.release();}catch(Exception ignored){}}
            final long duration=len;short[] pcm=StudioAudio.decode(file,start,start+window);float[] peaks=new float[pcm==null?0:Math.min(1400,pcm.length)];
            for(int i=0;i<peaks.length;i++){int peak=0;for(int j=i*pcm.length/peaks.length;j<(i+1)*pcm.length/peaks.length;j++)peak=Math.max(peak,Math.abs((int)pcm[j]));peaks[i]=peak/32768f;}
            handler.post(()->{if(project!=null&&project.id.equals(p.id)&&project.start==p.start&&project.end==p.end&&project.audio.equals(p.audio)&&project.audioStart==p.audioStart&&editTimeline==view){audioLength=duration;view.waveform(peaks,p.start,p.start+window);if(tab==3&&!project.audio.isEmpty())renderTools();}});
        }catch(Exception ignored){}});
    }
    final class Checker extends Drawable{Paint paint=new Paint();public void draw(Canvas c){int tile=dp(12);Rect r=getBounds();for(int y=r.top;y<r.bottom;y+=tile)for(int x=r.left;x<r.right;x+=tile){paint.setColor(((x/tile+y/tile)&1)==0?(dark?0xff313131:0xffececec):(dark?0xff414141:0xffd4d4d4));c.drawRect(x,y,Math.min(x+tile,r.right),Math.min(y+tile,r.bottom),paint);}}public void setAlpha(int a){}public void setColorFilter(ColorFilter cf){}public int getOpacity(){return PixelFormat.OPAQUE;}}
    interface IntAction{void apply(int value);}
    void slider(LinearLayout c,String name,int value,int max,IntAction action,java.util.function.IntFunction<String> valueText,Runnable finished){
        LinearLayout r=row();TextView tv=label(name,12,ink,true),val=label(valueText.apply(value),12,muted,false);r.addView(tv,new LinearLayout.LayoutParams(0,-2,1));r.addView(val);c.addView(r);
        SeekBar s=new SeekBar(this);s.setMax(Math.max(1,max));s.setProgress(value);s.setProgressTintList(ColorStateList.valueOf(accentForeground));s.setThumbTintList(ColorStateList.valueOf(accent));s.setContentDescription(name);c.addView(s,new LinearLayout.LayoutParams(-1,dp(31)));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){boolean touched;public void onStartTrackingTouch(SeekBar b){snapshot();touched=true;}public void onProgressChanged(SeekBar b,int p,boolean user){if(user){if(!touched){snapshot();touched=true;}action.apply(p);val.setText(valueText.apply(p));refreshUI();requestPreview();}}public void onStopTrackingTouch(SeekBar b){touched=false;save();if(finished!=null)finished.run();}});
    }
    void switchRow(LinearLayout c,String text,boolean value,java.util.function.Consumer<Boolean> action){Switch s=new Switch(this);s.setText(text);s.setTextSize(12);s.setTextColor(ink);s.setChecked(value);s.setThumbTintList(ColorStateList.valueOf(accent));c.addView(s,new LinearLayout.LayoutParams(-1,dp(36)));s.setOnCheckedChangeListener((v,b)->change(()->action.accept(b)));}
    void actionRow(LinearLayout c,Button... buttons){LinearLayout r=row();for(Button b:buttons)addCompact(r,b,1);c.addView(r);space(c,5);}
    void note(String s){TextView t=label(s,11,muted,false);tools.addView(t);space(tools,5);}
    void renderTools(){
        if(project==null||tools==null)return;tabRow.removeAllViews();
        String[] titles={s(R.string.ui_tiempo),s(R.string.ui_encuadre),s(R.string.ui_fotogramas),s(R.string.ui_audio),s(R.string.ui_texto)};
        
        for(int i=0;i<titles.length;i++){
            final int t=i;LinearLayout item=col();item.setGravity(Gravity.CENTER);item.setPadding(dp(1),dp(3),dp(1),dp(3));
            ImageView icon=new ImageView(this);icon.setScaleType(ImageView.ScaleType.CENTER);icon.setImageDrawable(new FaIcon(this,FaIcon.TOOLS[i],tab==i?accentForeground:muted,dp(20)));
            TextView name=label(titles[i],11,tab==i?accentForeground:ink,tab==i);name.setGravity(Gravity.CENTER);name.setSingleLine(true);
            name.setAutoSizeTextTypeUniformWithConfiguration(8,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(22),dp(22));ip.gravity=Gravity.CENTER_HORIZONTAL;item.addView(icon,ip);space(item,2);
            LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(17));np.gravity=Gravity.CENTER_HORIZONTAL;item.addView(name,np);
            item.setSelected(tab==i);item.setContentDescription(titles[i]+(tab==i?s(R.string.ui_seleccionado):""));item.setOnClickListener(v->{tab=t;cropMode=t==1;renderTools();refreshUI();});
            item.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x20ffffff:0x18000000),shape(tab==i?subtle:bg,10,0),null));
            LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(0,dp(47),1);cell.setMargins(dp(2),0,dp(2),0);tabRow.addView(item,cell);
        }
        tools.removeAllViews();
        switch(tab){
            case 0:
                note(s(R.string.ui_arrastra_los_bordes_pellizca_para_ampliar));
                slider(tools,s(R.string.ui_velocidad),Math.round((project.speed-.5f)*100),150,v->project.speed=(v+50)/100f,v->String.format(Locale.US,"%.2f×",(v+50)/100f),null);
                LinearLayout time=row();
                String exportText=(project.fps==0?s(R.string.ui_fps_auto):project.fps+" fps")+" · "+(project.quality<0?s(R.string.ui_calidad_auto):"Q "+project.quality);
                addCompact(time,compact(exportText,false,()->exportOptions(false)),2.3f);
                addCompact(time,compact(s(R.string.ui_dividir),false,this::split),1f);tools.addView(time);break;
            case 1:
                actionRow(tools,compact(s(R.string.ui_recortar),cropMode,()->{cropMode=true;renderTools();refreshUI();}),compact(s(R.string.ui_resultado),!cropMode,()->{cropMode=false;renderTools();refreshUI();}),compact(s(R.string.ui_restablecer),false,()->change(()->{project.top=project.bottom=project.left=project.right=0;project.anchorX=project.anchorY=.5f;})));
                actionRow(tools,compact(s(R.string.ui_ajustar),!project.fill,()->{cropMode=false;change(()->project.fill=false);}),compact(s(R.string.ui_rellenar),project.fill,()->{cropMode=false;change(()->project.fill=true);}));
                note(cropMode?s(R.string.ui_arrastra_las_esquinas_y_los_bordes_del_marco):s(R.string.ui_ajustar_conserva_la_imagen_rellenar_permite_moverla));break;
            case 2:
                note(s(R.string.ui_busca_un_fotograma_con_el_cabezal_o_las_flechas));
                actionRow(tools,compact(s(R.string.ui_corregir_fade),true,()->{if(cursor>project.start&&cursor<project.end)change(()->{project.freezeEnd=cursor;project.freezeFrame=cursor;});else toast(s(R.string.ui_selecciona_el_primer_fotograma_sin_fade_dentro_del_clip));}),compact(s(R.string.ui_eliminar_cuadro),false,()->change(()->project.deleted.add(cursor))));
                actionRow(tools,compact(marked<0?s(R.string.ui_marcar_cuadro):s(R.string.ui_sustituir_marcado),false,()->{if(marked<0){marked=cursor;renderTools();refreshUI();}else{change(()->project.replace.put(marked,cursor));marked=-1;renderTools();refreshUI();}}),compact(s(R.string.ui_restablecer),false,()->change(()->{project.deleted.clear();project.replace.clear();project.freezeEnd=project.freezeFrame=-1;marked=-1;})));
                note((marked<0?"":shortTime(marked)+s(R.string.ui_marcado))+project.deleted.size()+s(R.string.ui_eliminados)+project.replace.size()+s(R.string.ui_sustituidos)+(project.freezeEnd>=0?s(R.string.ui_fade_corregido):""));break;
            case 3:
                slider(tools,s(R.string.ui_volumen),project.volume,200,v->project.volume=v,v->v+" %",null);
                LinearLayout audio=row();Button mute=compact(project.mute?s(R.string.ui_activar_audio):s(R.string.ui_silenciar),project.mute,()->change(()->project.mute=!project.mute));addCompact(audio,mute,1);addCompact(audio,compact(project.normalize?s(R.string.ui_normalizacion):s(R.string.ui_normalizar),project.normalize,()->change(()->project.normalize=!project.normalize)),1);addCompact(audio,compact(s(R.string.ui_cambiar),false,()->picker(PICK_AUDIO,"audio/*")),1);tools.addView(audio);space(tools,5);
                if(!project.audio.isEmpty()){slider(tools,s(R.string.ui_inicio_del_audio),(int)Math.min(Integer.MAX_VALUE,project.audioStart/10),(int)Math.min(Integer.MAX_VALUE,Math.max(audioLength,project.audioStart)/10),v->project.audioStart=v*10L,v->shortTime(v*10L),this::loadWave);actionRow(tools,compact(s(R.string.ui_audio_original),false,()->{change(()->{project.audio="";project.audioStart=0;});loadWave();}));}break;
            case 4:
                note(project.text.isEmpty()?s(R.string.ui_sin_texto):project.text);
                actionRow(tools,compact(s(R.string.ui_editar_texto),true,()->ask(s(R.string.ui_texto_del_sticker),project.text,160,n->change(()->project.text=n))),compact(s(R.string.ui_quitar),false,()->change(()->project.text="")));break;
        }
    }
    void split(){if(cursor<=project.start+99||cursor>=project.end-99){toast(s(R.string.ui_elige_un_punto_dentro_del_clip));return;}try{StudioProject second=project.copy();second.id=StudioStore.token();second.start=cursor;second.name=project.name+" · 2";store.save(second);change(()->{project.end=cursor;project.name=project.name+" · 1";});toast(s(R.string.ui_segundo_proyecto_guardado_en_studio));}catch(Exception e){alert(s(R.string.ui_no_se_pudo_dividir),e.getMessage());}}
    void exportOptions(boolean run){
        if(project==null||busy||activeOptions!=null)return;stopPlayback();
        try{activeOptions=new ExportOptions(run,project.copy(),store.source(project.source));activeOptions.show();}
        catch(Exception e){activeOptions=null;alert(s(R.string.ui_no_se_pudieron_abrir_los_ajustes),e.getMessage());}
    }
    /** Export dialog owns a cancellable, generation-checked background estimate. */
    final class ExportOptions {
        final boolean run;final StudioProject base;final File source;final StudioSizeEstimator estimator;
        final int[] values=StudioEncodingPlan.USER_RATES;
        Dialog dialog;Spinner fps;Switch auto;SeekBar q;TextView qvalue,sizeValue,detail,status;ProgressBar meter;
        Button primary,verify,adjust;
        Future<?> task;Runnable pending;int generation;boolean closed,checking,suppress;
        StudioSizeEstimator.Forecast forecast;
        ExportOptions(boolean run,StudioProject p,File source){this.run=run;base=p;this.source=source;estimator=new StudioSizeEstimator(source,p);}
        StudioProject selected(){
            StudioProject p=base.copy();int index=fps.getSelectedItemPosition();p.fps=values[Math.max(0,Math.min(values.length-1,index))];p.quality=auto.isChecked()?-1:q.getProgress()+1;return p;
        }
        StudioRenderer.Candidate prepared(StudioProject p){return checkedCandidate!=null&&p.imageKey().equals(checkedKey)?checkedCandidate:null;}
        void show(){
            dialog=new Dialog(StudioActivity.this);
            LinearLayout layout=col();layout.setBackground(shape(surface,20,0));layout.setPadding(dp(20),dp(18),dp(20),dp(16));
            layout.addView(label(run?s(R.string.ui_exportar_sticker):s(R.string.ui_exportacion),20,ink,true));space(layout,5);
            layout.addView(label("512 × 512  ·  "+String.format(Locale.US,"%.2f s",base.duration()/1000f),12,muted,false));space(layout,15);
            ScrollView scroll=new ScrollView(StudioActivity.this);scroll.setVerticalScrollBarEnabled(true);scroll.setFillViewport(false);
            LinearLayout content=col();content.setPadding(0,0,0,dp(3));scroll.addView(content);
            content.addView(label(s(R.string.ui_fotogramas_por_segundo),13,ink,true));space(content,3);
            String[] names=new String[values.length];int selected=0;
            for(int i=0;i<values.length;i++){names[i]=values[i]==0?s(R.string.ui_automatico):values[i]+" fps";if(values[i]==base.fps)selected=i;}
            fps=new Spinner(StudioActivity.this,Spinner.MODE_DROPDOWN);ArrayAdapter<String> adapter=new ArrayAdapter<>(StudioActivity.this,android.R.layout.simple_spinner_item,names);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);fps.setAdapter(adapter);LayerDrawable spinnerBg=new LayerDrawable(new Drawable[]{shape(subtle,10,0),new FaIcon(StudioActivity.this,FaIcon.CHEVRON_DOWN,muted,dp(12))});spinnerBg.setLayerSize(1,dp(12),dp(12));spinnerBg.setLayerGravity(1,Gravity.END|Gravity.CENTER_VERTICAL);spinnerBg.setLayerInsetRelative(1,0,0,dp(12),0);fps.setBackground(spinnerBg);fps.setPaddingRelative(dp(10),0,dp(30),0);fps.setSelection(selected);fps.setContentDescription(s(R.string.ui_fotogramas_de_exportacion));content.addView(fps,new LinearLayout.LayoutParams(-1,dp(44)));
            space(content,8);LinearLayout qr=row();qr.addView(label(s(R.string.ui_calidad_webp),13,ink,true),new LinearLayout.LayoutParams(0,-2,1));
            auto=new Switch(StudioActivity.this);auto.setText("Auto");auto.setTextColor(ink);auto.setChecked(base.quality<0);auto.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{accent,muted}));auto.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{accentForeground,border}));qr.addView(auto,new LinearLayout.LayoutParams(-2,dp(38)));content.addView(qr);
            qvalue=label(auto.isChecked()?s(R.string.ui_auto_prioridad_a_la_fluidez):base.quality+" / 100",12,muted,false);content.addView(qvalue);
            q=new SeekBar(StudioActivity.this);q.setMax(99);q.setProgress(base.quality<0?79:Math.max(0,base.quality-1));q.setProgressTintList(ColorStateList.valueOf(accentForeground));q.setThumbTintList(ColorStateList.valueOf(accent));q.setEnabled(!auto.isChecked());q.setContentDescription(s(R.string.ui_calidad_de_compresion_webp));content.addView(q,new LinearLayout.LayoutParams(-1,dp(38)));
            space(content,9);
            LinearLayout budget=col();budget.setPadding(dp(13),dp(12),dp(13),dp(10));budget.setBackground(shape(bg,13,border));
            TextView budgetTitle=label(s(R.string.ui_peso_del_sticker),13,ink,true);budget.addView(budgetTitle);space(budget,6);
            sizeValue=label(s(R.string.ui_calculando),20,ink,true);budget.addView(sizeValue);space(budget,8);
            meter=new ProgressBar(StudioActivity.this,null,android.R.attr.progressBarStyleHorizontal);
            meter.setMax(StudioEncodingPlan.LIMIT);meter.setProgressTintList(ColorStateList.valueOf(accent));meter.setIndeterminateTintList(ColorStateList.valueOf(accent));budget.addView(meter,new LinearLayout.LayoutParams(-1,dp(7)));
            space(budget,8);detail=label("",12,muted,false);budget.addView(detail);
            space(budget,5);status=label("",12,muted,false);budget.addView(status);
            space(budget,9);verify=compact(s(R.string.ui_comprobar_peso_exacto),false,this::checkExact);verify.setTextSize(12);budget.addView(verify,new LinearLayout.LayoutParams(-1,dp(38)));
            adjust=compact(s(R.string.ui_ajustar_automaticamente),true,this::recommend);adjust.setTextSize(12);budget.addView(adjust,new LinearLayout.LayoutParams(-1,dp(38)));adjust.setVisibility(View.GONE);
            content.addView(budget);if(!base.mute){space(content,8);content.addView(label(s(R.string.ui_el_sonido_se_calcula_y_valida_por_separado),11,muted,false));}
            int maxScroll=dp(Math.max(250,Math.min(480,getResources().getConfiguration().screenHeightDp-195)));
            // A bounded viewport keeps the action buttons visible on smaller phones.
            scroll.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));layout.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
            space(layout,14);LinearLayout buttons=row();addCompact(buttons,compact(s(R.string.ui_cancelar),false,dialog::dismiss),1);primary=compact(run?s(R.string.ui_exportar):s(R.string.ui_aplicar),true,this::apply);addCompact(buttons,primary,1);layout.addView(buttons);
            dialog.setContentView(layout);
            dialog.setOnDismissListener(d->close());dialog.show();
            if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(36),dp(440)),-2);}
            content.post(()->{if(closed)return;int desired=content.getMeasuredHeight();if(desired>maxScroll){ViewGroup.LayoutParams lp=scroll.getLayoutParams();lp.height=maxScroll;scroll.setLayoutParams(lp);}});
            fps.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> parent,View v,int i,long id){if(!suppress)schedule();}public void onNothingSelected(android.widget.AdapterView<?> p){}});
            auto.setOnCheckedChangeListener((v,checked)->{q.setEnabled(!checked);qvalue.setText(checked?s(R.string.ui_auto_prioridad_a_la_fluidez):(q.getProgress()+1)+" / 100");if(!suppress)schedule();});
            q.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){if(!suppress&&!auto.isChecked())schedule();}public void onProgressChanged(SeekBar s,int v,boolean user){if(!auto.isChecked()){qvalue.setText((v+1)+" / 100");if(user&&!suppress)schedule();}}});
            schedule();
        }
        void enablePrimary(boolean enabled){primary.setEnabled(!run||enabled);primary.setAlpha(primary.isEnabled()?1:.48f);}
        void enableVerify(boolean enabled){verify.setEnabled(enabled);verify.setAlpha(enabled?1:.46f);}
        void cancelTask(){generation++;if(pending!=null){handler.removeCallbacks(pending);pending=null;}if(task!=null){task.cancel(true);task=null;}checking=false;}
        void schedule(){
            if(closed)return;cancelTask();final int g=generation;final StudioProject p=selected();
            StudioRenderer.Candidate cached=prepared(p);
            if(cached!=null){showExact(cached);return;}
            forecast=null;sizeValue.setText(s(R.string.ui_calculando));sizeValue.setTextColor(ink);meter.setIndeterminate(true);
            detail.setText(s(R.string.ui_analizando_la_seleccion_actual));status.setText(s(R.string.ui_la_estimacion_se_actualiza_con_tus_ajustes));status.setTextColor(muted);
            verify.setText(s(R.string.ui_comprobar_peso_exacto));enableVerify(false);adjust.setVisibility(View.GONE);enablePrimary(false);
            pending=()->{
                if(closed||g!=generation)return;
                task=estimates.submit(()->{
                    try{
                        StudioSizeEstimator.Forecast f=estimator.forecast(p.fps,p.quality,(m,d,n)->handler.post(()->{if(!closed&&g==generation){detail.setText(LocaleSettings.diagnostic(StudioActivity.this,m)+(n>0?"  ·  "+d+"/"+n:""));}}));
                        handler.post(()->{if(!closed&&g==generation){forecast=f;showForecast(f);}});
                    }catch(Exception e){handler.post(()->{if(!closed&&g==generation){meter.setIndeterminate(false);meter.setProgress(0);sizeValue.setText(s(R.string.ui_sin_estimacion));detail.setText(s(R.string.ui_no_se_pudo_analizar_el_video));status.setText(s(R.string.ui_puedes_comprobar_el_peso_exacto_antes_de_exportar));enableVerify(true);enablePrimary(false);}});}
                });
            };
            handler.postDelayed(pending,180);
        }
        void showMeter(long bytes,int color){meter.setIndeterminate(false);meter.setMax(StudioEncodingPlan.LIMIT);meter.setProgressTintList(ColorStateList.valueOf(color));meter.setProgress((int)Math.min(StudioEncodingPlan.LIMIT,Math.max(0,bytes)));sizeValue.setTextColor(color);}
        int good(){return dark?0xff80cca0:0xff237a4d;}
        int warn(){return dark?0xffe4b573:0xff925608;}
        int bad(){return dark?0xffee9492:0xffac3232;}
        void showForecast(StudioSizeEstimator.Forecast f){
            StudioSizeMath.Band b=f.band;int color=!b.fits()?bad():b.safe()?good():warn();
            showMeter(b.bytes,color);sizeValue.setText("≈ "+StudioSizeMath.kb(b.bytes)+" / 500 KB");
            StudioProject p=selected();detail.setText((p.fps==0||p.quality<0?s(R.string.ui_previsto):s(R.string.ui_seleccionado_2))+f.rate+" fps  ·  Q "+f.quality+(b.exact?"":s(R.string.ui_rango_orientativo)+StudioSizeMath.kb(b.low)+"–"+StudioSizeMath.kb(b.high)));
            if(!b.fits())status.setText(s(R.string.ui_probablemente_supera_el_limite)+(p.fps>0&&f.recommendRate<f.rate?s(R.string.ui_prueba)+f.recommendRate+s(R.string.ui_fps_o_auto):s(R.string.ui_reduce_la_calidad_o_la_duracion)));
            else if(!b.safe())status.setText(s(R.string.ui_cerca_del_limite_comprueba_el_peso_exacto));
            else status.setText(s(R.string.ui_estimacion_dentro_del_limite_el_peso_final_puede_variar));
            status.setTextColor(color);verify.setText(s(R.string.ui_comprobar_peso_exacto));enableVerify(true);enablePrimary(b.fits());
            adjust.setVisibility(!b.safe()?View.VISIBLE:View.GONE);updateAdjust();
        }
        void updateAdjust(){
            StudioProject p=selected();adjust.setText(p.fps>0?s(R.string.ui_usar_fps_automaticos):p.quality>=0?s(R.string.ui_usar_calidad_automatica):s(R.string.ui_reducir_calidad));
        }
        void recommend(){
            StudioProject p=selected();suppress=true;
            if(p.fps>0)fps.setSelection(0);
            else if(p.quality>=0)auto.setChecked(true);
            else{auto.setChecked(false);q.setProgress(9);}
            suppress=false;schedule();
        }
        void checkExact(){
            if(closed)return;
            if(checking){schedule();return;}
            final StudioProject p=selected();final int hint=forecast==null?0:forecast.rate;
            cancelTask();checking=true;final int g=generation;
            sizeValue.setText(s(R.string.ui_comprobando));sizeValue.setTextColor(ink);meter.setIndeterminate(true);detail.setText(s(R.string.ui_codificando_la_imagen_sin_guardar));
            status.setText(s(R.string.ui_si_cabe_se_reutilizara_al_exportar));status.setTextColor(muted);
            verify.setText(s(R.string.ui_cancelar_comprobacion));enableVerify(true);enablePrimary(false);adjust.setVisibility(View.GONE);
            task=estimates.submit(()->{try(StudioRenderer rr=new StudioRenderer(source)){
                StudioRenderer.Candidate c=rr.prepareImage(p,(m,d,n)->handler.post(()->{if(!closed&&g==generation){detail.setText(LocaleSettings.diagnostic(StudioActivity.this,m)+(n>0?"  ·  "+d+"/"+n:""));if(n>0){meter.setIndeterminate(false);meter.setMax(n);meter.setProgress(d);}else meter.setIndeterminate(true);}}),hint);
                handler.post(()->{if(!closed&&g==generation){checking=false;checkedCandidate=c;checkedKey=p.imageKey();showExact(c);}});
            }catch(Exception e){handler.post(()->{if(closed||g!=generation)return;checking=false;meter.setMax(StudioEncodingPlan.LIMIT);
                String message=e.getMessage()==null?s(R.string.ui_no_fue_posible_comprobar_el_archivo):LocaleSettings.diagnostic(StudioActivity.this,e.getMessage());boolean tooBig=message.contains("500 KB");
                showMeter(tooBig?StudioEncodingPlan.LIMIT:0,bad());sizeValue.setText(tooBig?"> 500 KB":s(R.string.ui_no_se_pudo_comprobar));
                detail.setText(tooBig?s(R.string.ui_no_cabe_con_los_ajustes_seleccionados):message);status.setText(tooBig?s(R.string.ui_ajusta_los_fps_la_calidad_o_acorta_el_clip):s(R.string.ui_intenta_comprobar_otra_vez));status.setTextColor(bad());
                verify.setText(s(R.string.ui_comprobar_otra_vez));enableVerify(true);enablePrimary(false);adjust.setVisibility(tooBig?View.VISIBLE:View.GONE);updateAdjust();
            });}});
        }
        void showExact(StudioRenderer.Candidate c){
            checking=false;meter.setMax(StudioEncodingPlan.LIMIT);showMeter(c.bytes.length,good());
            sizeValue.setText(StudioSizeMath.kb(c.bytes.length)+" / 500 KB");
            detail.setText(c.rate+s(R.string.ui_fps_calidad)+c.quality+" / 100");
            status.setText(s(R.string.ui_peso_comprobado_listo_para_exportar));status.setTextColor(good());adjust.setVisibility(View.GONE);
            verify.setText(s(R.string.ui_peso_exacto_comprobado));enableVerify(false);enablePrimary(true);
        }
        void apply(){
            if(closed||run&&!primary.isEnabled())return;
            StudioProject p=selected();StudioRenderer.Candidate candidate=prepared(p);
            int hint=candidate!=null?candidate.rate:forecast!=null?forecast.rate:0;
            if(p.fps!=project.fps||p.quality!=project.quality)change(()->{project.fps=p.fps;project.quality=p.quality;});
            dialog.dismiss();if(run)performExport(candidate,hint);
        }
        void close(){
            if(closed)return;closed=true;cancelTask();if(activeOptions==this)activeOptions=null;
            if(dialog!=null&&dialog.isShowing())dialog.dismiss();
            try{estimates.execute(estimator::close);}catch(java.util.concurrent.RejectedExecutionException ignored){}
        }
    }
    void startProgress(String message){
        operation++;busy=true;progress=new Dialog(this);LinearLayout c=col();c.setPadding(dp(20),dp(18),dp(20),dp(16));c.setBackground(shape(surface,18,0));
        TextView title=label(message,17,ink,true);c.addView(title);space(c,10);
        progressLabel=label(s(R.string.ui_preparando),13,muted,false);c.addView(progressLabel);space(c,12);
        progressBar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progressBar.setIndeterminate(true);progressBar.setProgressTintList(ColorStateList.valueOf(accent));progressBar.setIndeterminateTintList(ColorStateList.valueOf(accent));c.addView(progressBar,new LinearLayout.LayoutParams(-1,dp(8)));
        space(c,16);Button cancel=compact(s(R.string.ui_cancelar),false,()->{operation++;if(work!=null)work.cancel(true);finishProgress();});c.addView(cancel,new LinearLayout.LayoutParams(-1,dp(42)));
        progress.setContentView(c);progress.setCancelable(false);progress.show();if(progress.getWindow()!=null){progress.getWindow().setBackgroundDrawableResource(android.R.color.transparent);progress.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels-dp(48),-2);}
    }
    void finishProgress(){busy=false;if(progress!=null){progress.dismiss();progress=null;}progressLabel=null;progressBar=null;}
    void export(){if(project==null||busy)return;if(project.duration()>10000||project.duration()<100){alert(s(R.string.ui_duracion_del_sticker),s(R.string.ui_el_intervalo_resultante_debe_durar_de_0_1_a_10_segundos_ajusta_el_inicio));return;}exportOptions(true);}
    void performExport(StudioRenderer.Candidate prepared,int rateHint){
        if(busy||project==null)return;stopPlayback();
        StudioProject p=project.copy();startProgress(s(R.string.ui_exportando_sticker));final int op=operation;
        work=jobs.submit(()->{try(StudioRenderer r=new StudioRenderer(store.source(p.source))){
            StudioRenderer.Result result=r.export(store,p,prepared,rateHint,(msg,done,total)->handler.post(()->{if(op==operation&&progressLabel!=null&&progressBar!=null){
                progressLabel.setText(LocaleSettings.diagnostic(this,msg)+(total>0?"  ·  "+done+"/"+total:""));progressBar.setIndeterminate(total<=0);if(total>0){progressBar.setMax(total);progressBar.setProgress(done);}
            }}));
            handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();rendered=result;outputDialog();});
        }catch(Exception e){handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();new AlertDialog.Builder(this).setTitle(s(R.string.ui_no_se_pudo_exportar)).setMessage(e.getMessage()==null?s(R.string.ui_formato_no_compatible):LocaleSettings.diagnostic(this,e.getMessage())).setNegativeButton(s(R.string.ui_cerrar),null).setPositiveButton(s(R.string.ui_ajustes),(d,w)->exportOptions(true)).show();});}});
    }
    void outputDialog(){
        StudioRenderer.Result result=rendered;if(result==null||project==null)return;new AlertDialog.Builder(this).setTitle(s(R.string.ui_sticker_listo)).setMessage("512 × 512 · "+result.image.length/1000+" KB · "+result.fps+" fps · "+format(result.duration)+s(R.string.ui_calidad_webp_2)+result.quality+"/100 · "+result.frames+s(R.string.ui_fotogramas_codificados)+(result.sound==null?s(R.string.ui_sin_audio_3):s(R.string.ui_audio_2)+result.sound.length/1000+" KB")).setNegativeButton(s(R.string.ui_cerrar),null).setNeutralButton(s(R.string.ui_vista_previa),(d,w)->{try{File i=File.createTempFile("studio-preview-",".webp",getCacheDir());StudioStore.write(i,result.image);File a=null;if(result.sound!=null){a=File.createTempFile("studio-preview-",".opus",getCacheDir());StudioStore.write(a,result.sound);}showAsset(i,a);}catch(Exception e){toast(e.getMessage());}}).setPositiveButton(s(R.string.ui_guardar_en_paquete),(d,w)->choosePack()).show();
    }
    void choosePack(){List<PackProvider.Pack> packs=store.packs();List<String> labels=new ArrayList<>(),ids=new ArrayList<>();for(PackProvider.Pack p:packs)if(p.stickers.size()<30){labels.add(p.name+" ("+p.stickers.size()+"/30)");ids.add(p.id);}labels.add(s(R.string.ui_nuevo_paquete));new AlertDialog.Builder(this).setTitle(s(R.string.ui_guardar_en_paquete_local)).setItems(labels.toArray(new String[0]),(d,i)->{if(i==ids.size())createPack(this::saveResult);else saveResult(ids.get(i));}).show();}
    void saveResult(String id){ask(s(R.string.ui_emoji_del_sticker),"🙂",12,emoji->{try{store.add(id,rendered.image,rendered.sound,emoji,project.name);rendered=null;toast(s(R.string.ui_sticker_guardado));new AlertDialog.Builder(this).setTitle(s(R.string.ui_sticker_guardado)).setMessage(s(R.string.ui_puedes_seguir_editando_este_proyecto_o_abrir_el_paquete)).setNegativeButton(s(R.string.ui_seguir_editando),null).setPositiveButton(s(R.string.ui_ver_paquete),(d,w)->packPage(id)).show();}catch(Exception e){alert(s(R.string.ui_no_se_pudo_guardar),e.getMessage());}});}
    void showAsset(File image,File sound)throws Exception{
        Dialog d=new Dialog(this);LinearLayout c=col();c.setPadding(dp(16),dp(16),dp(16),dp(16));c.setBackground(shape(surface,20,0));ImageView v=new ImageView(this);v.setBackground(new Checker());v.setScaleType(ImageView.ScaleType.FIT_CENTER);c.addView(v,new LinearLayout.LayoutParams(-1,dp(280)));Drawable drawable=Build.VERSION.SDK_INT>=28?ImageDecoder.decodeDrawable(ImageDecoder.createSource(image)):new BitmapDrawable(getResources(),BitmapFactory.decodeFile(image.getAbsolutePath()));v.setImageDrawable(drawable);
        MediaPlayer m=sound==null?null:new MediaPlayer();if(m!=null){m.setDataSource(sound.getAbsolutePath());m.prepare();}
        Runnable play=()->{if(drawable instanceof Animatable){((Animatable)drawable).stop();((Animatable)drawable).start();}if(m!=null){m.seekTo(0);m.start();}};
        space(c,12);add(c,button(s(R.string.ui_repetir),true,play));space(c,6);add(c,button(s(R.string.ui_cerrar),false,d::dismiss));d.setContentView(c);d.setOnDismissListener(x->{if(drawable instanceof Animatable)((Animatable)drawable).stop();if(m!=null)m.release();if(image.getName().startsWith("studio-preview-")){image.delete();if(sound!=null)sound.delete();}if(rendered!=null&&project!=null)outputDialog();});d.show();if(d.getWindow()!=null){d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);d.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels-dp(32),-2);}play.run();
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==WHATSAPP){if(data!=null&&data.getStringExtra("validation_error")!=null)alert(s(R.string.ui_aviso_de_whatsapp),data.getStringExtra("validation_error"));return;}
        if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();startProgress(s(R.string.ui_importando_archivo));final int op=operation;
        work=jobs.submit(()->{String name=null;try{name=store.importFile(uri);final String source=name;if(req==PICK_VIDEO){StudioProject p=new StudioProject();p.name=s(R.string.ui_nuevo_meme);p.source=source;try(StudioRenderer r=new StudioRenderer(store.source(source))){p.length=r.duration;p.end=Math.min(10000,p.length);p.sourceFps=r.nativeFps;}String path=uri.getLastPathSegment();try(android.database.Cursor C=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(C!=null&&C.moveToFirst())path=C.getString(0);}catch(Exception ignored){}if(path!=null){int slash=path.lastIndexOf('/');p.name=path.substring(slash+1).replaceFirst("\\.[^.]+$","");if(p.name.length()>60)p.name=p.name.substring(0,60);}store.save(p);handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();open(p);});}else{handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();if(project!=null){change(()->{project.audio=source;project.audioStart=0;project.mute=false;});loadWave();}});}}catch(Exception e){if(name!=null)try{store.source(name).delete();}catch(Exception ignored){}handler.post(()->{if(!busy||op!=operation||isDestroyed())return;finishProgress();alert(s(R.string.ui_no_se_pudo_importar),e.getMessage());});}});
    }
    @Override public void onBackPressed(){if(busy){toast(s(R.string.ui_cancela_o_espera_a_que_termine_la_operacion));return;}if(project!=null){save();library();}else if(viewingPack!=null)library();else super.onBackPressed();}
}
