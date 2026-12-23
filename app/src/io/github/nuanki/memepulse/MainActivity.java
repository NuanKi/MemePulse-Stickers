package io.github.nuanki.memepulse;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.ImageDecoder;
import android.graphics.Typeface;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.*;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import static io.github.nuanki.memepulse.PackState.Status;
import static io.github.nuanki.memepulse.LayoutMetrics.*;
import static io.github.nuanki.memepulse.WhatsAppBridge.NORMAL;
import static io.github.nuanki.memepulse.WhatsAppBridge.BUSINESS;

/** Adwaita-inspired, native Android UI; native UI, offline-first catalogue with background HTTPS synchronization. */
public final class MainActivity extends Activity {
    private static final int HOME=0,DETAIL=1,MANAGE=2,SETTINGS=3,ADD_REQUEST=42;
    private static final int PRIMARY=0,SECONDARY=1,FLAT=2,DANGER=3;
    private int bg,surface,subtle,border,ink,muted,accent,accentInk,good,goodBg,warning,warningBg,destructive;
    private boolean dark;
    private SharedPreferences prefs;
    private String themeMode,accentId;
    private boolean autoSound,reduceMotion;
    private int settingsScroll=0;
    private List<PackProvider.Pack> packs=Collections.emptyList();
    private CatalogStore catalog;
    private CatalogStore.Snapshot snapshot;
    private final ExecutorService syncWorker=Executors.newSingleThreadExecutor();
    private boolean syncing,autoSync=true;
    private String catalogMessage="";
    private TextView homeCatalog,settingsCatalog;
    private Button settingsSync;
    private Map<String,PackState> states=new HashMap<>();
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private int queryGeneration=0,screen=HOME,filter=0,homeScroll=0,detailScroll=0;
    private boolean refreshing,refreshAgain,statesDirty,started,manageFromDetail;
    private String selectedId,pendingId,pendingApp;
    private ScrollView contentScroll;
    private FrameLayout screenHost;
    private TextView homeSummary;
    private ImageButton homeRefresh;
    private Button manageRefresh;
    private LinearLayout homeItems;
    private final Button[] filterButtons=new Button[3];
    private ThumbnailLoader thumbnails;
    private final ExecutorService previewWorker=Executors.newSingleThreadExecutor();
    private Future<?> previewFuture;
    // 4 dp ramp: gutters 16/24, card padding 16, group gaps 24, thumbnail gaps 8.
    private Dialog preview;
    private MediaPlayer player;
    private Animatable animation;
    private int playGeneration;
    private ImageView previewImage;
    private TextView previewTitle,previewInfo;
    private Button previous,next,replay;
    private PackProvider.Pack previewPack;
    private int previewIndex;

    @Override public void onCreate(Bundle saved){
        prefs=getSharedPreferences("preferences",MODE_PRIVATE);
        themeMode=Appearance.theme(prefs.getString("theme",Appearance.SYSTEM));
        accentId=Appearance.accent(prefs.getString("accent",Appearance.DEFAULT_ACCENT)).id;
        autoSound=prefs.getBoolean("auto_sound",true);
        reduceMotion=prefs.getBoolean("reduce_motion",false);
        boolean systemDark=(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        dark=Appearance.dark(themeMode,systemDark);
        // Choose the actual framework theme before creating the Activity so dialogs,
        // switches and other native UI match a forced light/dark preference.
        int theme=getResources().getIdentifier(dark?"MemePulseDarkTheme":"MemePulseLightTheme","style",getPackageName());
        if(theme!=0)setTheme(theme);
        super.onCreate(saved);
        palette();
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        catalog=CatalogStore.get(this);snapshot=catalog.snapshot();packs=snapshot.packs;
        autoSync=prefs.getBoolean("auto_sync",true);
        thumbnails=new ThumbnailLoader(snapshot,handler,()->reduceMotion);
        screenHost=new FrameLayout(this);screenHost.setBackgroundColor(bg);setContentView(screenHost);
        if(saved!=null){
            selectedId=saved.getString("selected");screen=saved.getInt("screen");filter=saved.getInt("filter");
            homeScroll=saved.getInt("homeScroll");detailScroll=saved.getInt("detailScroll");settingsScroll=saved.getInt("settingsScroll");
            manageFromDetail=saved.getBoolean("manageFromDetail");pendingId=saved.getString("pendingId");pendingApp=saved.getString("pendingApp");
            if((screen==DETAIL||screen==MANAGE)&&find(selectedId)==null)screen=HOME;
        }
        render(false);
    }
    private void palette(){
        // Neutral surfaces, Adwaita-style blue accent, semantic status colors and generous rounding.
        if(dark){
            bg=0xff242424;surface=0xff303030;subtle=0xff3a3a3a;border=0xff464646;ink=0xfff4f4f4;muted=0xffc1c1c1;
            accent=0xff78aeed;accentInk=0xff10243e;good=0xffa1dda9;goodBg=0xff253e2b;warning=0xfff2cb7d;warningBg=0xff463a24;destructive=0xffff9595;
        }else{
            bg=0xfff6f5f4;surface=0xffffffff;subtle=0xffeeedeb;border=0xffe0dfdd;ink=0xff242424;muted=0xff646464;
            accent=0xff1c69c2;accentInk=Color.WHITE;good=0xff236a3b;goodBg=0xffe4f3e6;warning=0xff835b12;warningBg=0xffffedcc;destructive=0xffb3262e;
        }
        accent=Appearance.accent(accentId).color(dark);accentInk=Appearance.accentInk(dark);
    }
    @Override protected void onResume(){super.onResume();started=true;if(statesDirty){statesDirty=false;applyStatusChange();}adoptCatalogue();refresh();if(autoSync)syncCatalogue(false);}
    @Override protected void onPause(){super.onPause();started=false;if(preview!=null)preview.dismiss();}
    @Override protected void onDestroy(){queryGeneration++;worker.shutdownNow();syncWorker.shutdownNow();stopMedia();previewWorker.shutdownNow();if(thumbnails!=null)thumbnails.close();handler.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle out){
        rememberScroll();out.putString("selected",selectedId);out.putInt("screen",screen);out.putInt("filter",filter);
        out.putInt("homeScroll",homeScroll);out.putInt("detailScroll",detailScroll);out.putInt("settingsScroll",settingsScroll);out.putBoolean("manageFromDetail",manageFromDetail);
        out.putString("pendingId",pendingId);out.putString("pendingApp",pendingApp);super.onSaveInstanceState(out);
    }
    private void adoptCatalogue(){
        CatalogStore.Snapshot next=catalog.snapshot();
        if(next==snapshot)return;
        if(preview!=null)preview.dismiss();
        rememberScroll();snapshot=next;packs=next.packs;
        thumbnails.close();thumbnails=new ThumbnailLoader(snapshot,handler,()->reduceMotion);
        if((screen==DETAIL||screen==MANAGE)&&find(selectedId)==null){screen=HOME;selectedId=null;}
        render(true,Motion.Change.UPDATE);
    }
    private void syncCatalogue(boolean manual){
        if(syncing||isFinishing()||isDestroyed())return;
        syncing=true;updateRefreshUi();
        syncWorker.execute(()->{
            CatalogStore.Result result=catalog.sync(manual);
            handler.post(()->{
                if(isDestroyed()||isFinishing())return;
                syncing=false;
                if(!result.skipped)catalogMessage=result.message;
                adoptCatalogue();updateRefreshUi();
                if(!result.skipped)refresh();
            });
        });
    }
    private String catalogStatus(){
        if(syncing)return "Sincronizando catálogo…";
        if(!catalogMessage.isEmpty())return catalogMessage;
        long time=catalog.lastSuccess();
        if(time==0)return "Catálogo local · pendiente de sincronizar";
        return "Última sincronización: "+android.text.format.DateFormat.getDateFormat(this).format(new java.util.Date(time))+" "+android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(time));
    }
    private void refreshAll(){syncCatalogue(true);refresh();}
    private void openRepository(){openLink(GitHubCatalog.LINK);}
    private void openLink(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(RuntimeException ignored){Toast.makeText(this,"No se pudo abrir GitHub",Toast.LENGTH_SHORT).show();}
    }
    private void refresh(){
        if(isFinishing()||isDestroyed())return;
        if(refreshing){refreshAgain=true;return;}
        int generation=++queryGeneration;refreshing=true;updateRefreshUi();
        worker.execute(()->{
            Map<String,PackState> result=WhatsAppBridge.all(getApplicationContext(),packs);
            handler.post(()->{
                if(generation!=queryGeneration||isFinishing()||isDestroyed())return;
                boolean changed=!states.equals(result);
                states=result;refreshing=false;
                if(started){
                    updateRefreshUi();
                    // No root rebuild when the whitelist result is unchanged.
                    // On home, only the pack list is updated; filters/header stay in place.
                    if(changed)applyStatusChange();
                }else if(changed)statesDirty=true;
                if(refreshAgain){refreshAgain=false;if(started)refresh();}
            });
        });
    }
    private void applyStatusChange(){
        updateRefreshUi();
        if(screen==HOME&&homeItems!=null){renderHomeItems();Motion.contentChange(homeItems,reduceMotion,dp(XS));}
        else if(screen==DETAIL||screen==MANAGE)render(true,Motion.Change.UPDATE);
    }
    private String summaryText(){
        int installed=0,ready=0;boolean known=true;
        for(PackProvider.Pack p:packs){if(!p.ready())continue;ready++;PackState st=state(p);if(st.added())installed++;if(st.checking()||st.uncertain())known=false;}
        return refreshing?"Comprobando WhatsApp…":known?installed+" de "+ready+" añadidos a WhatsApp":installed+" confirmados en WhatsApp";
    }
    private void updateRefreshUi(){
        if(screen==HOME){
            if(homeSummary!=null){String label=summaryText();if(!label.contentEquals(homeSummary.getText()))homeSummary.setText(label);}
            if(homeRefresh!=null){homeRefresh.setEnabled(!refreshing&&!syncing);homeRefresh.setAlpha(refreshing||syncing?.5f:1f);}
            if(homeCatalog!=null)homeCatalog.setText(catalogStatus());
        }else if(screen==MANAGE&&manageRefresh!=null){
            manageRefresh.setText(refreshing?"Comprobando…":"Comprobar estado");manageRefresh.setEnabled(!refreshing);
        }else if(screen==SETTINGS){
            if(settingsCatalog!=null)settingsCatalog.setText(catalogStatus());
            if(settingsSync!=null){settingsSync.setEnabled(!syncing);settingsSync.setText(syncing?"Sincronizando…":"Sincronizar ahora");}
        }
    }
    private PackState state(PackProvider.Pack pack){
        PackState st=states.get(pack.id);
        return st!=null?st:new PackState(Status.CHECKING,Status.CHECKING);
    }
    private PackProvider.Pack find(String id){for(PackProvider.Pack p:packs)if(p.id.equals(id))return p;return null;}
    private void rememberScroll(){
        if(contentScroll==null)return;
        if(screen==HOME)homeScroll=contentScroll.getScrollY();
        if(screen==DETAIL)detailScroll=contentScroll.getScrollY();
        if(screen==SETTINGS)settingsScroll=contentScroll.getScrollY();
    }
    private void goDetail(PackProvider.Pack p){rememberScroll();selectedId=p.id;detailScroll=0;screen=DETAIL;render(false,Motion.Change.ENTER);}
    private void goManage(PackProvider.Pack p){
        rememberScroll();manageFromDetail=screen==DETAIL;selectedId=p.id;screen=MANAGE;render(false,Motion.Change.ENTER);
    }
    @Override public void onBackPressed(){
        if(screen==MANAGE){rememberScroll();screen=manageFromDetail?DETAIL:HOME;render(false,Motion.Change.BACK);}
        else if(screen==DETAIL||screen==SETTINGS){rememberScroll();screen=HOME;render(false,Motion.Change.BACK);}
        else super.onBackPressed();
    }
    private int pageWidthDp(){return LayoutMetrics.width(getResources().getConfiguration().screenWidthDp);}
    private int gutter(){return LayoutMetrics.gutter(pageWidthDp());}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius,int line){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(line!=0)d.setStroke(dp(1),line);return d;
    }
    private RippleDrawable ripple(int color,int radius,int line){
        return new RippleDrawable(ColorStateList.valueOf(dark?0x24ffffff:0x16000000),shape(color,radius,line),shape(Color.WHITE,radius,0));
    }
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    private void gap(LinearLayout l,int n){l.addView(new Space(this),new LinearLayout.LayoutParams(-1,dp(n)));}
    private void hgap(LinearLayout l,int n){l.addView(new Space(this),new LinearLayout.LayoutParams(dp(n),1));}
    private TextView text(String content,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(content);v.setTextSize(size);v.setTextColor(color);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);v.setIncludeFontPadding(false);v.setLineSpacing(dp(2),1f);return v;
    }
    private Button button(String label,int style,Runnable click){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(14);b.setLetterSpacing(0f);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setStateListAnimator(null);b.setElevation(0);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setMinHeight(dp(TARGET));b.setMinimumHeight(dp(TARGET));b.setGravity(Gravity.CENTER);pad(b,MD,SM);
        int fill=style==PRIMARY?accent:style==FLAT?Color.TRANSPARENT:subtle;
        b.setTextColor(style==PRIMARY?accentInk:style==DANGER?destructive:style==FLAT?accent:ink);
        b.setBackground(ripple(fill,12,0));b.setOnClickListener(v->click.run());Motion.press(b,reduceMotion,.985f);return b;
    }
    private void addButton(LinearLayout l,Button b){l.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    private void card(LinearLayout parent,LinearLayout content){content.setBackground(shape(surface,16,border));pad(content,CARD_PAD,CARD_PAD);parent.addView(content,new LinearLayout.LayoutParams(-1,-2));}
    private TextView badge(String label,int fg,int fill){
        TextView b=text(label,12,fg,true);pad(b,SM,XS);b.setBackground(shape(fill,12,0));return b;
    }
    private String stateLabel(PackState st){
        if(st.added())return st.available()?"Instalado parcialmente":"Instalado";
        if(st.checking())return "Comprobando…";
        if(st.uncertain())return "Estado no disponible";
        if(st.absent())return "Sin WhatsApp";
        return "Sin añadir";
    }
    private TextView stateBadge(PackState st){
        return badge(stateLabel(st),st.added()?good:st.uncertain()?warning:muted,st.added()?goodBg:st.uncertain()?warningBg:subtle);
    }
    private String statusLabel(Status s){
        switch(s){case ADDED:return "Instalado";case NOT_ADDED:return "Sin añadir";case ABSENT:return "No instalado";
            case CHECKING:return "Comprobando…";default:return "No se pudo comprobar";}
    }
    private TextView statusBadge(Status s){
        return badge(statusLabel(s),s==Status.ADDED?good:s==Status.UNKNOWN?warning:muted,s==Status.ADDED?goodBg:s==Status.UNKNOWN?warningBg:subtle);
    }
    private void placeBadge(LinearLayout l,TextView b){l.addView(b,new LinearLayout.LayoutParams(-2,-2));}
    private void render(boolean preserve){render(preserve,Motion.Change.NONE);}
    private void render(boolean preserve,Motion.Change motion){
        if(preserve)rememberScroll();
        homeSummary=null;homeRefresh=null;homeItems=null;manageRefresh=null;
        int previousScroll=screen==HOME?homeScroll:screen==DETAIL?detailScroll:screen==SETTINGS?settingsScroll:(preserve&&contentScroll!=null?contentScroll.getScrollY():0);
        LinearLayout root=col();root.setBackgroundColor(bg);root.addView(toolbar(),new LinearLayout.LayoutParams(-1,-2));
        View rule=new View(this);rule.setBackgroundColor(border);root.addView(rule,new LinearLayout.LayoutParams(-1,dp(1)));
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setClipToPadding(false);sc.setVerticalScrollBarEnabled(false);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));LinearLayout body=col();pad(body,gutter(),XL);
        // Avoid overly wide cards on a tablet while keeping the mobile layout full-width.
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        sc.addView(frame,new ScrollView.LayoutParams(-1,-2));
        android.widget.FrameLayout.LayoutParams fl=new android.widget.FrameLayout.LayoutParams(
            dp(pageWidthDp()),-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        frame.addView(body,fl);
        contentScroll=sc;
        PackProvider.Pack selected=find(selectedId);
        if(screen==SETTINGS)renderSettings(body);
        else if(screen==HOME||selected==null)renderHome(body);
        else if(screen==DETAIL){
            renderDetail(body,selected);divider(root);
            FrameLayout footer=new FrameLayout(this);footer.setBackgroundColor(bg);
            LinearLayout foot=col();pad(foot,gutter(),MD);addButton(foot,mainAction(selected));
            footer.addView(foot,new FrameLayout.LayoutParams(dp(pageWidthDp()),-2,Gravity.CENTER_HORIZONTAL));
            root.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        }
        else renderManage(body,selected);
        screenHost.setBackgroundColor(bg);
        if(Build.VERSION.SDK_INT>=28)root.setAccessibilityPaneTitle(screen==HOME?"Paquetes":screen==SETTINGS?"Ajustes":screen==DETAIL?"Detalles del paquete":"Gestionar paquete");
        Motion.show(screenHost,root,motion,reduceMotion,dp(24));
        if(previousScroll>0)sc.post(()->sc.scrollTo(0,previousScroll));
    }
    private LinearLayout toolbar(){
        LinearLayout bar=row();pad(bar,LG,SM);
        if(screen==HOME){
            ImageView logo=new ImageView(this);logo.setImageResource(getApplicationInfo().icon);
            logo.setContentDescription(null);bar.addView(logo,new LinearLayout.LayoutParams(dp(40),dp(40)));hgap(bar,MD);
            TextView title=text("MemePulse",20,ink,true);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            ImageButton menu=iconButton(SymbolIcon.MENU,"Abrir ajustes",()->{rememberScroll();screen=SETTINGS;render(false,Motion.Change.ENTER);});
            bar.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));
        }else{
            ImageButton back=iconButton(SymbolIcon.BACK,"Atrás",this::onBackPressed);bar.addView(back,new LinearLayout.LayoutParams(dp(TARGET),dp(TARGET)));hgap(bar,MD);
            TextView title=text(screen==SETTINGS?"Ajustes":screen==MANAGE?"Gestionar paquete":"Paquete",19,ink,true);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            if(screen==MANAGE){ImageButton b=iconButton(SymbolIcon.REFRESH,"Comprobar estado",this::refresh);bar.addView(b,new LinearLayout.LayoutParams(dp(TARGET),dp(TARGET)));}
        }
        return bar;
    }
    private ImageButton iconButton(int symbol,String description,Runnable click){
        ImageButton b=new ImageButton(this);b.setImageDrawable(new SymbolIcon(symbol,ink,dp(24),getResources().getConfiguration().getLayoutDirection()==View.LAYOUT_DIRECTION_RTL));
        b.setScaleType(ImageView.ScaleType.CENTER);b.setPadding(0,0,0,0);b.setBackground(ripple(subtle,12,0));b.setContentDescription(description);
        b.setMinimumWidth(dp(TARGET));b.setMinimumHeight(dp(TARGET));b.setOnClickListener(v->click.run());Motion.press(b,reduceMotion,.96f);return b;
    }
    /** Symbolic header icons share the same grid/weight; no allocations in draw(). */
    private static final class SymbolIcon extends Drawable {
        static final int MENU=0,BACK=1,REFRESH=2;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final int size,kind;final boolean rtl;
        final RectF arc=new RectF(4.5f,4.5f,19.5f,19.5f);
        SymbolIcon(int kind,int color,int s,boolean rtl){this.kind=kind;this.rtl=rtl;size=s;p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.0f);p.setStrokeCap(Paint.Cap.ROUND);}
        @Override public void draw(Canvas c){
            c.save();c.translate(getBounds().left,getBounds().top);c.scale(getBounds().width()/24f,getBounds().height()/24f);
            if(kind==MENU){c.drawLine(4,6,20,6,p);c.drawLine(4,12,20,12,p);c.drawLine(4,18,20,18,p);}
            else if(kind==BACK){if(rtl){c.translate(24,0);c.scale(-1,1);}c.drawLine(19,12,5,12,p);c.drawLine(5,12,11,6,p);c.drawLine(5,12,11,18,p);}
            else {c.drawArc(arc,42,300,false,p);c.drawLine(19.5f,5.5f,19.5f,12,p);c.drawLine(19.5f,12,13.5f,12,p);}
            c.restore();
        }
        @Override public int getIntrinsicWidth(){return size;} @Override public int getIntrinsicHeight(){return size;}
        @Override public void setAlpha(int a){p.setAlpha(a);} @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private void renderSettings(LinearLayout body){
        body.addView(text("Apariencia",17,ink,true));gap(body,8);
        LinearLayout appearance=col();card(body,appearance);
        appearance.addView(text("Tema",16,ink,true));gap(appearance,4);
        appearance.addView(text("Elige cómo se muestra MemePulse.",13,muted,false));gap(appearance,12);
        boolean stacked=LayoutMetrics.stackSegments(pageWidthDp(),getResources().getConfiguration().fontScale);
        LinearLayout modes=stacked?col():row();modes.setBackground(shape(subtle,12,0));pad(modes,3,3);
        String[] names={"Sistema","Claro","Oscuro"};String[] keys={Appearance.SYSTEM,Appearance.LIGHT,Appearance.DARK};
        for(int i=0;i<keys.length;i++){
            final String key=keys[i];boolean selected=key.equals(themeMode);
            Button b=button(names[i],SECONDARY,()->setThemeMode(key));
            b.setTextColor(selected?accentInk:muted);b.setBackground(ripple(selected?accent:Color.TRANSPARENT,10,0));
            b.setSelected(selected);b.setContentDescription(names[i]+(selected?", seleccionado":""));
            modes.addView(b,stacked?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));
        }
        appearance.addView(modes);gap(appearance,LG);divider(appearance);gap(appearance,LG);
        appearance.addView(text("Color de acento",16,ink,true));gap(appearance,4);
        appearance.addView(text(Appearance.accent(accentId).label,13,muted,false));gap(appearance,12);
        int columns=getResources().getConfiguration().screenWidthDp<360||getResources().getConfiguration().fontScale>1.25f?2:4;
        for(int start=0;start<Appearance.ACCENTS.length;start+=columns){
            LinearLayout swatches=row();
            for(int j=start;j<Math.min(start+columns,Appearance.ACCENTS.length);j++){
                if(j>start)hgap(swatches,XS);
                swatches.addView(swatch(Appearance.ACCENTS[j]),new LinearLayout.LayoutParams(0,-2,1));
            }
            appearance.addView(swatches);if(start+columns<Appearance.ACCENTS.length)gap(appearance,XS);
        }
        gap(appearance,LG);divider(appearance);gap(appearance,SM);
        appearance.addView(toggleRow("Reducir movimiento","Limita las transiciones de la interfaz.",reduceMotion,checked->{
            reduceMotion=checked;prefs.edit().putBoolean("reduce_motion",checked).apply();render(true);
        }));
        gap(body,XL);body.addView(text("Reproducción",17,ink,true));gap(body,SM);
        LinearLayout playerPrefs=col();card(body,playerPrefs);
        playerPrefs.addView(toggleRow("Audio automático","Reproduce el sonido al abrir un sticker.",autoSound,checked->{
            autoSound=checked;prefs.edit().putBoolean("auto_sound",checked).apply();
        }));
        gap(body,XL);body.addView(text("Catálogo",17,ink,true));gap(body,SM);
        LinearLayout syncPrefs=col();card(body,syncPrefs);
        syncPrefs.addView(toggleRow("Sincronización automática","Comprueba nuevos stickers al abrir la app.",autoSync,checked->{
            autoSync=checked;prefs.edit().putBoolean("auto_sync",checked).apply();if(checked)syncCatalogue(false);
        }));gap(syncPrefs,MD);divider(syncPrefs);gap(syncPrefs,MD);
        settingsCatalog=text(catalogStatus(),14,muted,false);settingsCatalog.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);syncPrefs.addView(settingsCatalog);gap(syncPrefs,SM);
        settingsSync=button(syncing?"Sincronizando…":"Sincronizar ahora",SECONDARY,()->syncCatalogue(true));settingsSync.setEnabled(!syncing);addButton(syncPrefs,settingsSync);gap(syncPrefs,SM);
        syncPrefs.addView(settingsRow("Repositorio de stickers",GitHubCatalog.REPO,this::openRepository));
        gap(body,XL);body.addView(text("Información",17,ink,true));gap(body,SM);
        LinearLayout info=col();card(body,info);
        info.addView(settingsRow("Ayuda","Cómo añadir, gestionar y reproducir stickers",this::help));gap(info,6);divider(info);gap(info,6);
        info.addView(settingsRow("Crear paquetes","Guía para contribuir al catálogo",()->openLink(GitHubCatalog.GUIDE)));gap(info,6);divider(info);gap(info,6);
        info.addView(settingsRow("Privacidad","Datos y permisos de MemePulse",()->openLink(GitHubCatalog.PRIVACY)));gap(info,6);divider(info);gap(info,6);
        info.addView(settingsRow("Acerca de MemePulse","Versión 7.0",this::about));gap(info,6);divider(info);gap(info,6);
        info.addView(settingsRow("Restablecer ajustes","Vuelve a los valores predeterminados",this::resetSettings));
        gap(body,12);
    }
    private LinearLayout toggleRow(String title,String subtitle,boolean checked,java.util.function.Consumer<Boolean> change){
        LinearLayout r=row();r.setMinimumHeight(dp(TARGET));
        LinearLayout labels=col();labels.addView(text(title,16,ink,true));gap(labels,XS);labels.addView(text(subtitle,13,muted,false));
        r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));hgap(r,MD);
        Switch toggle=new Switch(this);toggle.setChecked(checked);toggle.setContentDescription(title);
        int[][] states={{android.R.attr.state_checked},{}};
        toggle.setThumbTintList(new ColorStateList(states,new int[]{accent,muted}));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{blend(accent,surface,.52f),border}));
        toggle.setMinWidth(dp(TARGET));toggle.setMinHeight(dp(TARGET));
        toggle.setOnCheckedChangeListener((v,value)->change.accept(value));
        r.addView(toggle,new LinearLayout.LayoutParams(-2,dp(TARGET)));
        labels.setOnClickListener(v->toggle.setChecked(!toggle.isChecked()));return r;
    }
    private int blend(int a,int b,float k){
        return Color.rgb(Math.round(Color.red(a)*k+Color.red(b)*(1-k)),Math.round(Color.green(a)*k+Color.green(b)*(1-k)),Math.round(Color.blue(a)*k+Color.blue(b)*(1-k)));
    }
    private void divider(LinearLayout parent){View v=new View(this);v.setBackgroundColor(border);parent.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private LinearLayout swatch(Appearance.Accent a){
        boolean selected=a.id.equals(accentId);
        LinearLayout item=col();item.setGravity(Gravity.CENTER);pad(item,2,7);
        item.setBackground(ripple(selected?subtle:Color.TRANSPARENT,11,selected?accent:0));
        item.setClickable(true);item.setFocusable(true);item.setSelected(selected);
        item.setContentDescription(a.label+(selected?", color seleccionado":", seleccionar color"));
        FrameLayout ring=new FrameLayout(this);ring.setBackground(shape(selected?a.color(dark):Color.TRANSPARENT,26,0));pad(ring,3,3);
        TextView circle=text(selected?"✓":"",18,Appearance.accentInk(dark),true);circle.setGravity(Gravity.CENTER);circle.setBackground(shape(a.color(dark),24,selected?surface:0));
        ring.addView(circle,new FrameLayout.LayoutParams(-1,-1));item.addView(ring,new LinearLayout.LayoutParams(dp(44),dp(44)));gap(item,4);
        TextView name=text(a.label,12,selected?ink:muted,selected);name.setGravity(Gravity.CENTER);item.addView(name,new LinearLayout.LayoutParams(-1,-2));
        item.setOnClickListener(v->setAccent(a.id));Motion.press(item,reduceMotion,.96f);return item;
    }
    private LinearLayout settingsRow(String title,String subtitle,Runnable action){
        LinearLayout r=row();r.setBackground(ripple(Color.TRANSPARENT,10,0));pad(r,XS,SM);r.setMinimumHeight(dp(54));r.setFocusable(true);r.setClickable(true);
        LinearLayout labels=col();labels.addView(text(title,16,ink,true));gap(labels,2);labels.addView(text(subtitle,13,muted,false));r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));hgap(r,10);
        TextView chevron=text("›",24,muted,false);r.addView(chevron,new LinearLayout.LayoutParams(-2,-2));r.setContentDescription(title+", "+subtitle);r.setOnClickListener(v->action.run());Motion.press(r,reduceMotion,.99f);return r;
    }
    private void setThemeMode(String mode){
        if(themeMode.equals(mode))return;
        themeMode=Appearance.theme(mode);prefs.edit().putString("theme",themeMode).apply();rememberScroll();recreate();
    }
    private void setAccent(String id){
        if(accentId.equals(id))return;
        accentId=Appearance.accent(id).id;prefs.edit().putString("accent",accentId).apply();palette();render(true,Motion.Change.UPDATE);
    }
    private void resetSettings(){
        showAlert(new AlertDialog.Builder(this).setTitle("Restablecer ajustes")
            .setMessage("Se recuperarán el tema del sistema, el acento azul, las animaciones, la sincronización y el audio automático. Tus paquetes no se modificarán.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Restablecer",(d,w)->{
                prefs.edit().remove("theme").remove("accent").remove("auto_sound").remove("reduce_motion").remove("auto_sync").apply();rememberScroll();recreate();
            }));
    }
    private void about(){
        showAlert(new AlertDialog.Builder(this).setTitle("MemePulse 7.0")
            .setMessage("Paquetes de stickers animados con audio y editor Studio local.\n\nDiseño inspirado en Adwaita de GNOME. MemePulse sincroniza el catálogo público de GitHub y conserva los stickers en el dispositivo para usar sin conexión. Tus preferencias se guardan localmente.")
            .setPositiveButton("Cerrar",null));
    }
    private void configureDialogMotion(Dialog d){
        Window w=d.getWindow();if(w==null)return;
        int style=getResources().getIdentifier("MemePulseDialogMotion","style",getPackageName());
        w.setWindowAnimations(Motion.enabled(reduceMotion)?style:0);
    }
    private void showAlert(AlertDialog.Builder builder){
        AlertDialog dialog=builder.create();configureDialogMotion(dialog);dialog.show();
        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
            Button b=dialog.getButton(which);if(b!=null)b.setTextColor(accent);
        }
    }
    private void renderHome(LinearLayout body){
        int stickers=0,sounds=0;
        for(PackProvider.Pack p:packs){stickers+=p.stickers.size();sounds+=p.sounds();}
        body.addView(text("Tus paquetes",28,ink,true));gap(body,SM);
        body.addView(text(packs.size()+" paquetes · "+stickers+" stickers · "+sounds+" con audio",14,muted,false));gap(body,LG);
        LinearLayout summary=row();summary.setBackground(shape(subtle,12,0));pad(summary,MD,XS);
        homeSummary=text(summaryText(),14,ink,true);homeSummary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout summaryLabels=col();summaryLabels.addView(homeSummary);gap(summaryLabels,XS);
        homeCatalog=text(catalogStatus(),12,muted,false);homeCatalog.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);summaryLabels.addView(homeCatalog);
        summary.addView(summaryLabels,new LinearLayout.LayoutParams(0,-2,1));
        homeRefresh=iconButton(SymbolIcon.REFRESH,"Sincronizar catálogo y estado de WhatsApp",this::refreshAll);
        summary.addView(homeRefresh,new LinearLayout.LayoutParams(dp(TARGET),dp(TARGET)));body.addView(summary);gap(body,LG);
        addButton(body,button("＋ Studio · Crear stickers",PRIMARY,()->startActivity(new Intent(this,StudioActivity.class))));gap(body,LG);
        boolean stacked=LayoutMetrics.stackSegments(pageWidthDp(),getResources().getConfiguration().fontScale);
        LinearLayout filters=stacked?col():row();filters.setBackground(shape(subtle,13,0));pad(filters,XS,XS);
        String[] labels={"Todos","Instalados","Sin añadir"};
        for(int i=0;i<labels.length;i++){final int f=i;Button b=button(labels[i],SECONDARY,()->changeFilter(f));
            filterButtons[i]=b;filters.addView(b,stacked?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));
        }
        updateFilters();body.addView(filters);gap(body,LG);
        homeItems=col();body.addView(homeItems,new LinearLayout.LayoutParams(-1,-2));renderHomeItems();updateRefreshUi();
    }
    private void updateFilters(){
        for(int i=0;i<filterButtons.length;i++){Button b=filterButtons[i];if(b==null)continue;boolean selected=filter==i;
            b.setBackground(ripple(selected?surface:Color.TRANSPARENT,10,selected?border:0));
            b.setTextColor(selected?ink:muted);b.setSelected(selected);b.setContentDescription(b.getText()+(selected?", seleccionado":""));
        }
    }
    private void changeFilter(int f){
        if(filter==f||homeItems==null)return;
        filter=f;updateFilters();renderHomeItems();Motion.contentChange(homeItems,reduceMotion,dp(XS));
    }
    private void renderHomeItems(){
        if(homeItems==null)return;
        homeItems.removeAllViews();boolean any=false;
        for(PackProvider.Pack p:packs){if(p.ready()?state(p).matches(filter):filter!=1){renderPack(homeItems,p);gap(homeItems,MD);any=true;}}
        if(!any){
            LinearLayout empty=col();card(homeItems,empty);empty.addView(text(refreshing?"Comprobando paquetes…":filter==1?"No hay paquetes instalados confirmados":"No hay paquetes sin añadir confirmados",17,ink,true));gap(empty,SM);
            empty.addView(text("Puedes revisar todos los paquetes o actualizar el estado.",14,muted,false));gap(empty,MD);
            addButton(empty,button("Ver todos",SECONDARY,()->changeFilter(0)));
        }
        gap(homeItems,SM);homeItems.addView(text("Toca un sticker para reproducirlo.",13,muted,false));
    }
    private void renderPack(LinearLayout parent,PackProvider.Pack p){
        LinearLayout c=col();card(parent,c);
        packHeader(c,p);gap(c,12);
        int columns=LayoutMetrics.previewColumns(pageWidthDp());
        thumbnails(c,p,Math.min(columns,p.stickers.size()),columns,false);
        gap(c,SM);LinearLayout bottom=row();TextView info=text(p.stickers.size()+(p.stickers.size()==1?" sticker":" stickers")+" · "+p.sounds()+" con audio",13,muted,false);
        bottom.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        Button all=button(p.stickers.size()==1?"Ver sticker ›":"Ver todos ›",FLAT,()->goDetail(p));bottom.addView(all,new LinearLayout.LayoutParams(-2,-2));c.addView(bottom);
        gap(c,XS);addButton(c,mainAction(p));
    }
    private void packHeader(LinearLayout c,PackProvider.Pack p){
        LinearLayout r=row();ImageView tray=new ImageView(this);tray.setScaleType(ImageView.ScaleType.FIT_CENTER);tray.setBackground(shape(subtle,12,0));pad(tray,4,4);
        loadThumb(tray,p.id+"/"+p.tray);tray.setContentDescription(null);r.addView(tray,new LinearLayout.LayoutParams(dp(56),dp(56)));hgap(r,12);
        LinearLayout labels=col();labels.addView(text(p.name,18,ink,true));gap(labels,4);placeBadge(labels,p.ready()?stateBadge(state(p)):badge("En preparación",warning,warningBg));
        r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);
    }
    private void thumbnails(LinearLayout c,PackProvider.Pack p,int count,int columns,boolean full){
        // Square tiles keep the native sticker transparency and never add white strokes.
        int height=dp(Math.max(TARGET,LayoutMetrics.tileDp(pageWidthDp(),columns,full)));
        for(int start=0;start<count;start+=columns){
            LinearLayout r=row();for(int j=0;j<columns;j++){
                final int idx=start+j;FrameLayout tile=new FrameLayout(this);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,1);if(j>0)lp.setMarginStart(dp(SM));r.addView(tile,lp);
                if(idx>=count){tile.setVisibility(View.INVISIBLE);continue;}
                tile.setBackground(ripple(subtle,12,0));tile.setClipToOutline(true);tile.setFocusable(true);
                PackProvider.Sticker sticker=p.stickers.get(idx);
                ImageView pic=new ImageView(this);pic.setScaleType(ImageView.ScaleType.FIT_CENTER);pad(pic,XS,XS);loadThumb(pic,p.id+"/"+sticker.image);tile.addView(pic,new FrameLayout.LayoutParams(-1,-1));
                TextView play=badge(sticker.sound.isEmpty()?"▶":"♪",ink,surface);play.setTextSize(11);pad(play,5,2);
                FrameLayout.LayoutParams bl=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END);bl.setMargins(0,0,dp(4),dp(4));tile.addView(play,bl);
                if(sticker.temporary){
                    TextView temp=badge("Temporal",ink,surface);temp.setTextSize(10);pad(temp,4,2);
                    FrameLayout.LayoutParams tl=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);tl.setMargins(dp(4),dp(4),0,0);tile.addView(temp,tl);
                }
                tile.setContentDescription("Reproducir sticker "+(idx+1)+(sticker.sound.isEmpty()?", sin audio":", con audio")+(sticker.temporary?", temporal":""));tile.setOnClickListener(v->showPreview(p,idx));Motion.press(tile,reduceMotion,.96f);
            }c.addView(r);if(start+columns<count)gap(c,SM);
        }
    }
    private void loadThumb(ImageView v,String path){thumbnails.load(v,path);}
    private void renderDetail(LinearLayout body,PackProvider.Pack p){
        LinearLayout head=col();card(body,head);packHeader(head,p);gap(head,MD);
        head.addView(text(p.stickers.size()+(p.stickers.size()==1?" sticker animado":" stickers animados")+" · "+p.sounds()+" con audio",14,muted,false));gap(body,XL);
        body.addView(text("Stickers",22,ink,true));gap(body,XS);body.addView(text("Toca uno para ver la animación y escuchar el audio.",14,muted,false));gap(body,12);
        thumbnails(body,p,p.stickers.size(),LayoutMetrics.detailColumns(pageWidthDp()),true);
    }
    private Button mainAction(PackProvider.Pack p){
        if(!p.ready()){
            int missing=3-p.stickers.size();
            String label=missing>0?"Faltan "+missing+(missing==1?" sticker":" stickers"):"Máximo 30 stickers";
            Button b=button(label,SECONDARY,()->{});b.setEnabled(false);b.setTextColor(muted);return b;
        }
        PackState s=state(p);
        switch(s.action()){
            case ADD:return button("＋ Añadir a "+WhatsAppBridge.label(s.normal==Status.NOT_ADDED?NORMAL:BUSINESS),PRIMARY,()->openPackDialog(p,s.normal==Status.NOT_ADDED?NORMAL:BUSINESS));
            case MANAGE:return button(s.added()?"Gestionar paquete":"Añadir o gestionar",s.added()?SECONDARY:PRIMARY,()->{
                PackState.Target target=state(p).target();
                if(target==PackState.Target.NORMAL)openPackDialog(p,NORMAL);
                else if(target==PackState.Target.BUSINESS)openPackDialog(p,BUSINESS);
                else goManage(p);
            });
            case INSTALL:return button("Instalar WhatsApp",PRIMARY,()->store(NORMAL));
            default:Button b=button("Comprobando…",SECONDARY,()->{});b.setEnabled(false);b.setAlpha(.65f);return b;
        }
    }
    private void renderManage(LinearLayout body,PackProvider.Pack p){
        packHeader(body,p);gap(body,8);body.addView(text(p.stickers.size()+(p.stickers.size()==1?" sticker":" stickers")+" · "+p.sounds()+" con audio",14,muted,false));gap(body,20);
        PackState s=state(p);
        for(String pkg:new String[]{NORMAL,BUSINESS}){
            Status status=NORMAL.equals(pkg)?s.normal:s.business;
            if(status==Status.ABSENT&&!s.absent())continue;
            LinearLayout group=col();card(body,group);
            group.addView(text(WhatsAppBridge.label(pkg),18,ink,true));gap(group,XS);placeBadge(group,statusBadge(status));gap(group,MD);
            if(status==Status.ADDED){
                addButton(group,button("Gestionar en "+WhatsAppBridge.label(pkg),PRIMARY,()->openPackDialog(p,pkg)));
            }else if(status==Status.NOT_ADDED||status==Status.UNKNOWN){
                if(status==Status.UNKNOWN){group.addView(text("No pudimos verificar el estado. WhatsApp mostrará las opciones disponibles.",14,muted,false));gap(group,12);}
                addButton(group,button((status==Status.UNKNOWN?"Abrir diálogo de ":"Añadir a ")+WhatsAppBridge.label(pkg),PRIMARY,()->openPackDialog(p,pkg)));
            }else if(status==Status.ABSENT)addButton(group,button("Instalar "+WhatsAppBridge.label(pkg),PRIMARY,()->store(pkg)));
            else group.addView(text("Consultando el estado del paquete…",14,muted,false));
            gap(body,12);
        }
        manageRefresh=button(refreshing?"Comprobando…":"Comprobar estado",SECONDARY,this::refresh);manageRefresh.setEnabled(!refreshing);addButton(body,manageRefresh);gap(body,MD);
        body.addView(text("WhatsApp abre su diálogo de gestión para el paquete seleccionado. El estado se comprueba automáticamente al regresar.",13,muted,false));
    }
    private void openWhatsApp(String pkg){
        try{
            Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
            if(i==null)throw new ActivityNotFoundException();
            startActivity(i);
        }catch(RuntimeException e){showAlert(new AlertDialog.Builder(this).setTitle("No se pudo abrir WhatsApp").setMessage("Comprueba que la aplicación esté instalada y actualizada.").setPositiveButton("Aceptar",null));}
    }
    private void store(String pkg){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+pkg)));}
        catch(RuntimeException e){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id="+pkg)));}catch(RuntimeException err){Toast.makeText(this,"No se pudo abrir la tienda.",Toast.LENGTH_LONG).show();}}
    }
    private void openPackDialog(PackProvider.Pack p,String pkg){
        if(!p.ready())return;
        try{pendingId=p.id;pendingApp=pkg;startActivityForResult(WhatsAppBridge.packDialog(p,pkg),ADD_REQUEST);}
        catch(RuntimeException e){pendingId=null;pendingApp=null;showAlert(new AlertDialog.Builder(this).setTitle("No se pudo abrir el diálogo").setMessage("Comprueba que "+WhatsAppBridge.label(pkg)+" esté instalado y actualizado. También puedes abrir WhatsApp para gestionar tus stickers.").setNegativeButton("Cerrar",null).setNeutralButton("Abrir WhatsApp",(d,w)->openWhatsApp(pkg)).setPositiveButton("Actualizar WhatsApp",(d,w)->store(pkg)));}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=ADD_REQUEST)return;
        String id=pendingId,pkg=pendingApp;pendingId=null;pendingApp=null;
        if(result==RESULT_OK){
            // Confirmation is not guessed from the activity result: the provider remains the source of truth.
            Toast.makeText(this,"Confirmación recibida. Comprobando estado…",Toast.LENGTH_SHORT).show();
        }else if(data!=null){
            String error=data.getStringExtra("validation_error");
            if(error!=null&&!error.trim().isEmpty()){
                AlertDialog.Builder notice=new AlertDialog.Builder(this).setTitle("WhatsApp devolvió un aviso").setMessage(error).setPositiveButton("Cerrar",null);
                if(pkg!=null)notice.setNeutralButton("Abrir WhatsApp",(d,w)->openWhatsApp(pkg));
                showAlert(notice);
            }
        }
        if(started)refresh();
        if(id!=null&&pkg!=null)handler.postDelayed(()->{if(started)refresh();},650);
    }
    private void help(){
        showAlert(new AlertDialog.Builder(this).setTitle("Ayuda")
          .setMessage("Añade un paquete desde su tarjeta. Si ya está instalado, el botón cambia a Gestionar paquete. Toca cualquier sticker para reproducir su animación y audio. Los paquetes en preparación se pueden previsualizar; necesitan al menos 3 stickers para importarse.\n\nGestionar paquete abre el diálogo original de WhatsApp, que ofrece las acciones disponibles para ese paquete. Los sonidos requieren WhatsApp 2.26.48.10 o posterior.\n\nEl catálogo se sincroniza desde GitHub; los stickers siguen disponibles sin conexión. Si WhatsApp no actualiza un paquete instalado, usa su diálogo de gestión.\n\nPersonaliza el tema, el color de acento, las animaciones, la sincronización y el audio automático desde Ajustes.")
          .setPositiveButton("Entendido",null));
    }
    private void showPreview(PackProvider.Pack p,int index){
        if(preview!=null)preview.dismiss();
        previewPack=p;previewIndex=index;Dialog dialog=new Dialog(this);preview=dialog;dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);LinearLayout controls=col();pad(controls,LG,LG);scroll.addView(controls);
        LinearLayout titleRow=row();previewTitle=text("",20,ink,true);titleRow.addView(previewTitle,new LinearLayout.LayoutParams(0,-2,1));
        Button close=button("Cerrar",SECONDARY,dialog::dismiss);titleRow.addView(close,new LinearLayout.LayoutParams(-2,-2));controls.addView(titleRow);gap(controls,MD);
        previewImage=new ImageView(this);previewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);previewImage.setBackground(shape(subtle,16,0));
        int size=dp(Math.max(132,Math.min(300,Math.min(pageWidthDp()-80,getResources().getConfiguration().screenHeightDp-210))));
        LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(size,size);ilp.gravity=Gravity.CENTER_HORIZONTAL;controls.addView(previewImage,ilp);gap(controls,MD);
        previewInfo=text("",14,muted,false);previewInfo.setGravity(Gravity.CENTER);controls.addView(previewInfo);gap(controls,12);
        replay=button("Reproducir de nuevo",PRIMARY,()->playPreview(true));addButton(controls,replay);gap(controls,8);
        LinearLayout nav=row();previous=button("‹ Anterior",SECONDARY,()->movePreview(-1));next=button("Siguiente ›",SECONDARY,()->movePreview(1));
        nav.addView(previous,new LinearLayout.LayoutParams(0,-2,1));hgap(nav,8);nav.addView(next,new LinearLayout.LayoutParams(0,-2,1));controls.addView(nav);
        dialog.setContentView(scroll);
        configureDialogMotion(dialog);
        dialog.setOnDismissListener(d->{stopMedia();if(preview==dialog){preview=null;previewPack=null;previewImage=null;previewInfo=null;}});
        dialog.show();Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(shape(surface,18,0));w.setLayout(Math.min(dp(420),getResources().getDisplayMetrics().widthPixels-dp(24)),-2);w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.55f);}
        playPreview(false);
    }
    private void movePreview(int direction){
        if(previewPack==null)return;
        int n=previewIndex+direction;if(n>=0&&n<previewPack.stickers.size()){previewIndex=n;playPreview(false,direction);}
    }
    private void playPreview(boolean explicitAudio){playPreview(explicitAudio,0);}
    private void playPreview(boolean explicitAudio,int direction){
        if(previewPack==null||previewImage==null)return;
        stopMedia();int generation=++playGeneration;
        PackProvider.Sticker s=previewPack.stickers.get(previewIndex);String base=previewPack.id+"/";
        previewTitle.setText("Sticker "+(previewIndex+1)+" de "+previewPack.stickers.size());
        previewImage.setContentDescription("Vista previa del sticker "+(previewIndex+1));
        final CatalogStore.Snapshot selectedSnapshot=snapshot;
        boolean playSound=!s.sound.isEmpty()&&(autoSound||explicitAudio);
        previewInfo.setText((s.temporary?"Temporal · ":"")+(s.sound.isEmpty()?"Sin audio":playSound?"Con audio":"Audio disponible · reproducción automática desactivada"));
        replay.setText(!s.sound.isEmpty()&&!autoSound?"Reproducir con audio":"Reproducir de nuevo");
        previous.setEnabled(previewIndex>0);previous.setAlpha(previewIndex>0?1:.5f);
        next.setEnabled(previewIndex+1<previewPack.stickers.size());next.setAlpha(previewIndex+1<previewPack.stickers.size()?1:.5f);
        if(previewImage.getDrawable()==null){
            android.graphics.Bitmap cached=thumbnails.cached(base+s.image);
            if(cached!=null)previewImage.setImageBitmap(cached);
        }
        // Keep the previous frame visible until the new drawable is decoded.
        // One generation guards rapid next/back/replay taps and dismissed dialogs.
        previewFuture=previewWorker.submit(()->{
            Drawable d=null;
            try {
                if(Build.VERSION.SDK_INT>=28)d=ModernPreview.decode(selectedSnapshot,base+s.image);
                else d=decodeStill(selectedSnapshot,base+s.image);
            }catch(Exception ignored){try{d=decodeStill(selectedSnapshot,base+s.image);}catch(Exception ignoredAgain){}}
            final Drawable decoded=d;
            handler.post(()->{
                if(generation!=playGeneration||preview==null||previewImage==null)return;
                if(decoded==null){previewImage.setImageDrawable(null);previewInfo.setText("No se pudo cargar el sticker.");return;}
                previewImage.setImageDrawable(decoded);if(decoded instanceof Animatable)animation=(Animatable)decoded;
                if(direction!=0)Motion.previewStep(previewImage,reduceMotion,dp(12)*direction);
                if(!playSound){if(animation!=null)animation.start();return;}
                startAudio(selectedSnapshot,base+s.sound,generation);
            });
        });
    }
    private Drawable decodeStill(CatalogStore.Snapshot selectedSnapshot,String path)throws java.io.IOException{
        try(InputStream in=selectedSnapshot.open(path)){return new BitmapDrawable(getResources(),BitmapFactory.decodeStream(in));}
    }
    private void startAudio(CatalogStore.Snapshot selectedSnapshot,String path,int generation){
        try{
            MediaPlayer m=new MediaPlayer();player=m;
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
            try(AssetFileDescriptor afd=selectedSnapshot.fd(path)){m.setDataSource(afd.getFileDescriptor(),afd.getStartOffset(),afd.getLength());}
            m.setOnPreparedListener(v->{if(generation!=playGeneration||player!=m)return;try{v.start();if(animation!=null)animation.start();}catch(RuntimeException e){playbackError(generation);}});
            m.setOnErrorListener((v,what,extra)->{playbackError(generation);return true;});m.prepareAsync();
        }catch(Exception e){playbackError(generation);}
    }
    @android.annotation.TargetApi(28)
    private static final class ModernPreview {
        static Drawable decode(CatalogStore.Snapshot source,String path)throws java.io.IOException{
            java.io.File file=source.disk(path);
            Drawable d=ImageDecoder.decodeDrawable(file==null?ImageDecoder.createSource(source.assets,path):ImageDecoder.createSource(file));
            if(d instanceof AnimatedImageDrawable)((AnimatedImageDrawable)d).setRepeatCount(0);
            return d;
        }
    }
    private void playbackError(int generation){
        if(generation!=playGeneration)return;
        if(previewInfo!=null)previewInfo.setText("No se pudo reproducir el audio.");
        if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}
        if(animation!=null)animation.start();
    }
    private void stopMedia(){
        playGeneration++;
        if(previewFuture!=null){previewFuture.cancel(true);previewFuture=null;}
        if(previewImage!=null)Motion.reset(previewImage);
        if(animation!=null){animation.stop();animation=null;}
        if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}
    }
}
