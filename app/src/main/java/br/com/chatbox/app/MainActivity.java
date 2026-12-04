package br.com.chatbox.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import android.text.InputType;
import android.util.Base64;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.MessageDigest;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final String API = "https://script.google.com/macros/s/AKfycbzuoWpKsoGyR8mh5_RuSnsfNZbBc9eWqms6ilRbNFH_47Xuv_dZhFzEJJsnwKaiohnC_Q/exec";
    private SharedPreferences prefs;
    private LinearLayout page;
    private boolean signedIn;
    private int fg, bg, green = Color.rgb(7,94,84);
    private int panel, muted;
    private LinearLayout section;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("chatbox_preview", MODE_PRIVATE);
        login();
    }
    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private void screen(String title) {
        boolean dark = prefs.getBoolean("dark", false);
        bg = dark ? 0xff171b1b : Color.WHITE;
        fg = dark ? Color.WHITE : 0xff202124;
        getWindow().setStatusBarColor(green);
        getWindow().setNavigationBarColor(green);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(24),dp(20),dp(24));
        page.setBackgroundColor(bg);
        scroll.addView(page);
        setContentView(scroll);
        TextView head = new TextView(this);
        head.setText(title); head.setTextColor(Color.WHITE); head.setTextSize(25);
        head.setBackgroundColor(green); head.setPadding(dp(16),dp(20),dp(16),dp(20));
        page.addView(head);
    }
    private TextView label(String s) {
        TextView t=new TextView(this); t.setText(s); t.setTextColor(fg); t.setTextSize(16);
        t.setPadding(0,dp(12),0,dp(8)); page.addView(t); return t;
    }
    private EditText input(String hint, boolean password) {
        EditText e=new EditText(this); e.setSingleLine(true); e.setHint(hint);
        e.setTextColor(fg); e.setHintTextColor(0xff888888);
        e.setInputType(password ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT);
        page.addView(e); return e;
    }
    private void button(String s, Runnable r) {
        Button b=new Button(this); b.setText(s); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));
        page.addView(b); b.setOnClickListener(v->r.run());
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
    private byte[] hash(String pass, byte[] salt) throws Exception {
        PBEKeySpec spec=new PBEKeySpec(pass.toCharArray(),salt,210000,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }
    private void login() {
        onHome=false;
        signedIn=false;
        boolean first=!prefs.contains("hash");
        screen("Chat Box");
        label("Versão de teste • acesso local neste aparelho");
        label(first?"Cadastre seu primeiro acesso":"Entre com seu usuário e senha");
        EditText user=input("Usuário",false), pass=input("Senha",true);
        EditText confirm=first?input("Confirme a senha",true):null;
        button(first?"Cadastrar e entrar":"Entrar",()->{
            String u=user.getText().toString().trim(), p=pass.getText().toString();
            try {
                if(first) {
                    if(u.isEmpty() || p.length()<8 || !p.equals(confirm.getText().toString())) {toast("Informe usuário e confirme uma senha de pelo menos 8 caracteres.");return;}
                    byte[] salt=new byte[32]; new SecureRandom().nextBytes(salt);
                    prefs.edit().putString("user",u).putString("salt",Base64.encodeToString(salt,Base64.NO_WRAP)).putString("hash",Base64.encodeToString(hash(p,salt),Base64.NO_WRAP)).apply();
                } else if(!u.equals(prefs.getString("user","")) || !MessageDigest.isEqual(hash(p,Base64.decode(prefs.getString("salt",""),Base64.DEFAULT)),Base64.decode(prefs.getString("hash",""),Base64.DEFAULT))) {toast("Usuário ou senha inválidos.");return;}
                signedIn=true; home();
            } catch(Exception e) {toast("Não foi possível autenticar neste aparelho.");}
        });
        if(!first && prefs.getBoolean("biometric",false)) button("Entrar com biometria",()->authenticateBiometric(()->{signedIn=true;home();}));
        label("Login compartilhado e recuperação de senha ainda não estão habilitados.");
    }
    private void home() {
        onHome=true;
        if(!signedIn){login();return;}
        screen(prefs.getString("company","Chat Box"));
        displayPhoto();
        label("Conversas       Contatos");
        label("Mensagens recebidas por notificações do WhatsApp");
        if(!hasNotificationAccess()) {
            button("Autorizar leitura de notificações",this::notificationAccess);
        }
        showReceived();
        button("Atualizar conversas",this::home);
        button("Diagnóstico de mensagens",this::messageDiagnostics);
        button("Abrir WhatsApp para enviar",this::openChat);
        button("Configurações",this::settings);
        button("Testar comunicação com a API",()->check("status"));
        button("Verificar atualização",()->check("versao"));
        button("Sair",this::login);
    }
    private void openChat(){
        EditText number=new EditText(this);number.setInputType(InputType.TYPE_CLASS_PHONE);number.setHint("DDD e número do destinatário");
        new android.app.AlertDialog.Builder(this).setTitle("Abrir conversa no WhatsApp").setView(number)
            .setItems(new String[]{"WhatsApp normal","WhatsApp Business"},(d,i)->{
                String n=number.getText().toString().replaceAll("[^0-9]","");
                if(n.length()==10||n.length()==11)n="55"+n;
                if(!n.matches("[0-9]{10,15}")){toast("Número inválido.");return;}
                android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://wa.me/"+n));
                intent.setPackage(i==0?"com.whatsapp":"com.whatsapp.w4b");
                try{startActivity(intent);}catch(Exception e){toast("WhatsApp selecionado indisponível.");}
            }).setNegativeButton("Cancelar",null).show();
    }
    private String eventTime(String key){
        long value=prefs.getLong(key,0);
        return value==0?"Nenhum registro":java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(value));
    }
    private void messageDiagnostics(){
        boolean allowed=hasNotificationAccess();
        String info="Permissão Android: "+(allowed?"Autorizada":"Não autorizada")
            +"\nServiço: "+(allowed&&prefs.getBoolean("listener_connected",false)?"Conectado (último estado registrado)":"Não confirmado")
            +"\nWhatsApp normal: "+(prefs.getBoolean("personal_enabled",false)?"Ativado":"Desativado")
            +"\nWhatsApp Business: "+(prefs.getBoolean("business_enabled",false)?"Ativado":"Desativado")
            +"\nÚltima conexão: "+eventTime("listener_connected_at")
            +"\nÚltima notificação: "+eventTime("last_whatsapp_notification")
            +"\nÚltima mensagem salva: "+eventTime("last_message_saved")
            +"\n"+prefs.getString("listener_error","");
        new android.app.AlertDialog.Builder(this).setTitle("Diagnóstico de mensagens").setMessage(info)
            .setPositiveButton("OK",null).setNeutralButton("Permissões",(d,w)->notificationAccess())
            .setNegativeButton("Reconectar",(d,w)->{
                if(!hasNotificationAccess()){notificationAccess();return;}
                android.service.notification.NotificationListenerService.requestRebind(new android.content.ComponentName(this,WhatsAppNotifications.class));
                toast("Reconexão solicitada ao Android.");
            }).show();
    }
    private boolean hasNotificationAccess(){
        android.app.NotificationManager manager=getSystemService(android.app.NotificationManager.class);
        if(android.os.Build.VERSION.SDK_INT>=27)return manager.isNotificationListenerAccessGranted(new android.content.ComponentName(this,WhatsAppNotifications.class));
        String enabled=android.provider.Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
        return enabled!=null&&enabled.contains(getPackageName()+"/");
    }
    private void notificationAccess(){
        new android.app.AlertDialog.Builder(this).setTitle("Receber notificações do WhatsApp")
            .setMessage("O Android concede acesso amplo às notificações. O Chat Box filtrará apenas mensagens dos dois WhatsApps ativados, guardando-as neste aparelho. Não importa mensagens antigas nem mensagens enviadas por você. Se a chave estiver bloqueada, abra Informações do app e procure Permitir configurações restritas no menu do Android.")
            .setNeutralButton("Informações do app",(d,w)->startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName()))))
            .setNegativeButton("Cancelar",null).setPositiveButton("Autorizar",(d,w)->startActivity(new android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).show();
    }
    private void showReceived(){
        try{
            org.json.JSONArray rows=new org.json.JSONArray(prefs.getString("received_messages","[]"));
            if(rows.length()==0){label("Nenhuma mensagem nova capturada. Ative o WhatsApp desejado nos ajustes e permita notificações.");return;}
            for(int i=rows.length()-1;i>=0;i--){
                JSONObject row=rows.getJSONObject(i);
                TextView t=label(row.optString("sender")+" • "+row.optString("channel")+"\n"+row.optString("text"));
                t.setPadding(dp(12),dp(12),dp(12),dp(12));
                t.setBackground(rounded(prefs.getBoolean("dark",false)?0xff222a28:0xffe6f3ed,12));
            }
        }catch(Exception e){label("Não foi possível ler as mensagens locais.");}
    }
    private android.graphics.drawable.GradientDrawable rounded(int color,int radius) {
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView txt(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD); return t;
    }
    private void group(String name) {
        section=new LinearLayout(this);section.setOrientation(LinearLayout.VERTICAL);
        section.setBackground(rounded(panel,20));section.setPadding(dp(16),dp(16),dp(16),dp(8));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);
        page.addView(section,lp);
        if(!name.isEmpty()) {TextView t=txt(name,20,fg,true);t.setPadding(0,0,0,dp(10));section.addView(t);}
    }
    private LinearLayout item(String icon,String title,String subtitle) {
        LinearLayout row=new LinearLayout(this);row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(0,dp(12),0,dp(12));
        TextView symbol=txt(icon,22,0xff26a69a,true);
        row.addView(symbol,new LinearLayout.LayoutParams(dp(38),-2));
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);
        words.addView(txt(title,17,fg,true));TextView sub=txt(subtitle,13,muted,false);
        sub.setPadding(0,dp(5),0,0);words.addView(sub);
        row.addView(words,new LinearLayout.LayoutParams(0,-2,1));section.addView(row);
        return row;
    }
    private void action(String icon,String title,String subtitle,Runnable run) {
        LinearLayout row=item(icon,title,subtitle);
        row.addView(txt("›",26,muted,true));row.setOnClickListener(v->run.run());
    }
    private void toggle(String icon,String title,String subtitle,String key,boolean enabled) {
        LinearLayout row=item(icon,title,subtitle);
        Switch s=new Switch(this);s.setChecked(prefs.getBoolean(key,false));s.setEnabled(enabled);
        row.addView(s);s.setOnCheckedChangeListener((b,value)->{
            prefs.edit().putBoolean(key,value).apply();
            toast("Preferência salva neste aparelho.");
        });
    }
    private void editSetting(String title,String key,String hint,boolean phone) {
        EditText e=new EditText(this);e.setHint(hint);e.setText(prefs.getString(key,""));
        e.setInputType(phone?InputType.TYPE_CLASS_PHONE:InputType.TYPE_CLASS_TEXT);
        new android.app.AlertDialog.Builder(this).setTitle(title).setView(e)
            .setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,w)->{
                String v=e.getText().toString().trim();
                if(phone && !v.isEmpty()) {
                    v=v.replaceAll("[^0-9+]","");
                    if(!v.matches("[+]?[0-9]{10,15}")) {toast("Informe um número válido com DDD ou código do país.");return;}
                }
                prefs.edit().putString(key,v).apply();settings();
            }).show();
    }
    private String number(String key) {
        String n=prefs.getString(key,"");return n.isEmpty()?"Nenhum número cadastrado":n;
    }
    private void whatsapp(String title,String prefix) {
        String key=prefix+"_number";
        action("☎",title,number(key),()->editSetting(title,key,"+55 DDD número",true));
        toggle("●","Ativar / desativar","Captura local de novas notificações",prefix+"_enabled",!prefs.getString(key,"").isEmpty());
    }
    private void themePicker() {
        String[] modes={"Tema do celular","Claro","Escuro"};
        new android.app.AlertDialog.Builder(this).setTitle("Tema do aplicativo")
            .setSingleChoiceItems(modes,prefs.getInt("theme",prefs.getBoolean("dark",false)?2:1),(d,i)->{
                boolean dark=i==2||(i==0&&(getResources().getConfiguration().uiMode&48)==32);
                prefs.edit().putInt("theme",i).putBoolean("dark",dark).apply();d.dismiss();settings();
            }).setNegativeButton("Cancelar",null).show();
    }
    private void changeCredentials() {
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),0,dp(20),0);
        EditText old=new EditText(this), user=new EditText(this), pass=new EditText(this);
        old.setHint("Senha atual");old.setInputType(129);user.setHint("Novo usuário");user.setText(prefs.getString("user",""));
        pass.setHint("Nova senha (8 caracteres ou mais)");pass.setInputType(129);
        form.addView(old);form.addView(user);form.addView(pass);
        new android.app.AlertDialog.Builder(this).setTitle("Alterar usuário e senha").setView(form)
            .setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,w)->{
                try {
                    byte[] salt=Base64.decode(prefs.getString("salt",""),Base64.DEFAULT);
                    if(!MessageDigest.isEqual(hash(old.getText().toString(),salt),Base64.decode(prefs.getString("hash",""),Base64.DEFAULT))){toast("Senha atual incorreta.");return;}
                    String u=user.getText().toString().trim(),p=pass.getText().toString();
                    if(u.isEmpty()||p.length()<8){toast("Informe usuário e senha válida.");return;}
                    byte[] next=new byte[32];new SecureRandom().nextBytes(next);
                    prefs.edit().putString("user",u).putString("salt",Base64.encodeToString(next,Base64.NO_WRAP)).putString("hash",Base64.encodeToString(hash(p,next),Base64.NO_WRAP)).apply();
                    toast("Dados de acesso atualizados neste aparelho.");settings();
                }catch(Exception e){toast("Não foi possível alterar o acesso.");}
            }).show();
    }
    private void authenticateBiometric(Runnable success) {
        if(android.os.Build.VERSION.SDK_INT<28){toast("Biometria requer Android 9 ou superior.");return;}
        if(android.os.Build.VERSION.SDK_INT>=30){
            android.hardware.biometrics.BiometricManager manager=getSystemService(android.hardware.biometrics.BiometricManager.class);
            int status=manager.canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG);
            if(status!=android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS){
                new android.app.AlertDialog.Builder(this).setTitle("Cadastrar biometria no Android")
                    .setMessage("Cadastre uma digital nas configurações de segurança do celular e volte para ativar o acesso.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Abrir configurações",(d,w)->{
                        try{android.content.Intent intent=new android.content.Intent(android.provider.Settings.ACTION_BIOMETRIC_ENROLL);
                        intent.putExtra(android.provider.Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG);startActivity(intent);}
                        catch(Exception e){startActivity(new android.content.Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS));}
                    }).show();return;
            }
        }
        try{
            android.hardware.biometrics.BiometricPrompt.Builder builder=new android.hardware.biometrics.BiometricPrompt.Builder(this)
                .setTitle("Chat Box").setSubtitle("Confirme sua biometria").setNegativeButton("Cancelar",getMainExecutor(),(d,w)->{});
            if(android.os.Build.VERSION.SDK_INT>=30)builder.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG);
            builder.build().authenticate(new android.os.CancellationSignal(),getMainExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult r){if(!isFinishing())success.run();}
                @Override public void onAuthenticationError(int error,CharSequence message){toast(message.toString());}
            });
        }catch(Exception e){toast("Biometria indisponível neste aparelho.");}
    }
    private long backgroundAt=-1;
    private final int[] lockSeconds={0,30,60,300};
    private final String[] lockNames={"Imediatamente","30 segundos","1 minuto","5 minutos"};
    private String lockLabel(){return lockNames[Math.max(0,Math.min(3,prefs.getInt("lock_choice",2)))];}
    private void chooseLock(){
        new android.app.AlertDialog.Builder(this).setTitle("Tempo para bloquear")
            .setSingleChoiceItems(lockNames,prefs.getInt("lock_choice",2),(d,i)->{prefs.edit().putInt("lock_choice",i).apply();d.dismiss();settings();})
            .setNegativeButton("Cancelar",null).show();
    }
    private void choosePhoto(){
        android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        try{startActivityForResult(intent,71);}catch(Exception e){toast("Seletor de fotos indisponível.");}
    }
    private void displayPhoto(){
        File file=new File(getFilesDir(),"company.jpg");if(!file.exists())return;
        android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeFile(file.getPath());
        if(bitmap==null)return;
        ImageView photo=new ImageView(this);photo.setImageBitmap(bitmap);photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(72),dp(72));lp.gravity=android.view.Gravity.CENTER;page.addView(photo,lp);
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request!=71||result!=RESULT_OK||data==null||data.getData()==null||!signedIn)return;
        try{
            android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            try(InputStream in=getContentResolver().openInputStream(data.getData())){android.graphics.BitmapFactory.decodeStream(in,null,bounds);}
            if(bounds.outWidth<=0||bounds.outHeight<=0)throw new IOException();
            android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inSampleSize=1;
            while(Math.max(bounds.outWidth,bounds.outHeight)/opts.inSampleSize>1024)opts.inSampleSize*=2;
            android.graphics.Bitmap image;
            try(InputStream in=getContentResolver().openInputStream(data.getData())){image=android.graphics.BitmapFactory.decodeStream(in,null,opts);}
            if(image==null)throw new IOException();
            try(FileOutputStream out=openFileOutput("company.jpg",MODE_PRIVATE)){if(!image.compress(android.graphics.Bitmap.CompressFormat.JPEG,85,out))throw new IOException();}
            toast("Foto salva neste aparelho.");settings();
        }catch(Exception e){toast("Não foi possível salvar a foto.");}
    }
    private void settings() {
        onHome=false;
        if(!signedIn){login();return;}
        boolean dark=prefs.getBoolean("dark",false);
        bg=dark?0xff171b1b:0xfff2f5f2;panel=dark?0xff222a28:Color.WHITE;
        fg=dark?0xfff2f5f3:0xff172323;muted=dark?0xffa9bbb5:0xff586b64;
        getWindow().setStatusBarColor(green);getWindow().setNavigationBarColor(green);
        getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(bg);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(16),dp(18),dp(16),dp(16));
        scroll.addView(page);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        TextView title=txt("Configurações",28,fg,true);title.setPadding(0,0,0,dp(18));page.addView(title);
        displayPhoto();
        group("");item("▦","Aplicativo","Versão 0.5.0 (5)");
        Button update=new Button(this);update.setAllCaps(false);update.setText("↻  Verificar atualização");update.setTextColor(Color.WHITE);
        update.setBackground(rounded(0xff075e54,24));section.addView(update,new LinearLayout.LayoutParams(-1,dp(46)));
        update.setOnClickListener(v->check("versao"));
        group("WhatsApp");
        whatsapp("WhatsApp normal","personal");whatsapp("WhatsApp Business","business");
        action("↻","Permissão de notificações",hasNotificationAccess()?"Autorizada":"Necessária para receber mensagens",this::notificationAccess);
        action("ⓘ","Diagnóstico de mensagens","Verificar serviço e últimas mensagens",this::messageDiagnostics);
        group("Respostas automáticas");
        toggle("↪","Redirecionamento automático","Preferência local • envio ainda indisponível","auto_enabled",true);
        action("✉","Mensagem automática",prefs.getString("auto_message","Configurar mensagem de atendimento"),()->editSetting("Mensagem automática","auto_message","Olá! Entre em contato com nossa empresa.",false));
        action("☎","Número para atendimento",number("business_number"),()->editSetting("Número da empresa","business_number","+55 DDD número",true));
        group("Segurança e acesso");
        LinearLayout bioRow=item("⚿","Acesso por digital", "Usar biometria cadastrada no Android");
        Switch bio=new Switch(this);bio.setChecked(prefs.getBoolean("biometric",false));bioRow.addView(bio);
        bio.setOnClickListener(v->{
            if(!bio.isChecked()){prefs.edit().putBoolean("biometric",false).apply();return;}
            bio.setChecked(false);
            authenticateBiometric(()->{prefs.edit().putBoolean("biometric",true).apply();bio.setChecked(true);toast("Acesso biométrico ativado.");});
        });
        action("◉","Biometria facial","Disponibilidade definida pelo Android",()->new android.app.AlertDialog.Builder(this).setTitle("Biometria facial").setMessage("O Android seleciona a modalidade biométrica compatível. O Chat Box não consegue selecionar somente o rosto.").setPositiveButton("Configurar no Android",(d,w)->startActivity(new android.content.Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS))).setNegativeButton("Voltar",null).show());
        action("◷","Tempo para bloquear",lockLabel(),this::chooseLock);
        action("⚙","Alterar usuário e senha","Acesso local",this::changeCredentials);
        action("↪","Sair da conta","Encerra a sessão deste aparelho",this::login);
        group("Aparência");
        String[] themes={"Tema do celular","Claro","Escuro"};
        action("◐","Tema do aplicativo",themes[prefs.getInt("theme",dark?2:1)],this::themePicker);
        group("Empresa");
        action("▣","Nome da empresa",prefs.getString("company","Chat Box"),()->editSetting("Nome da empresa","company","Chat Box",false));
        action("▧","Foto da empresa",new File(getFilesDir(),"company.jpg").exists()?"Alterar foto":"Escolher foto",this::choosePhoto);
        group("Funcionários");
        action("♟","Gerenciar funcionários","Cadastro compartilhado ainda pendente",()->toast("Integração de funcionários ainda não disponível."));
        group("");action("ⓘ","Sobre","Versão 0.5.0 • protótipo Android",()->new android.app.AlertDialog.Builder(this).setTitle("Chat Box 0.5.0").setMessage("Captura local de notificações. Envio, sincronização completa e banco de dados compartilhado ainda pendentes.").setPositiveButton("OK",null).show());
        action("↻","Testar comunicação","Consultar status do Apps Script",()->check("status"));
        LinearLayout nav=new LinearLayout(this);nav.setGravity(android.view.Gravity.CENTER);nav.setBackgroundColor(panel);
        TextView chat=txt("▣  Conversas",15,muted,true),settings=txt("⚙  Ajustes",15,0xff26a69a,true);
        for(TextView t:new TextView[]{chat,settings}){t.setGravity(android.view.Gravity.CENTER);nav.addView(t,new LinearLayout.LayoutParams(0,dp(58),1));}
        chat.setOnClickListener(v->home());settings.setOnClickListener(v->settings());root.addView(nav);
    }
    private void check(String action) {
        TextView result=label("Consultando API...");
        new Thread(()->{
            HttpURLConnection conn=null;
            try {
                conn=(HttpURLConnection)new URL(API+"?acao="+action).openConnection();
                conn.setConnectTimeout(15000);conn.setReadTimeout(15000);
                if(conn.getResponseCode()!=200)throw new IOException();
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(InputStream in=conn.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){bytes.write(buf,0,n);if(bytes.size()>1048576)throw new IOException();}}
                JSONObject data=new JSONObject(bytes.toString(StandardCharsets.UTF_8.name()));
                String msg;
                if(!data.optBoolean("sucesso"))msg="A API informou um erro.";
                else if(action.equals("status"))msg=data.optBoolean("bancoConectado")?"API online • banco conectado":"API respondeu, banco não confirmado";
                else msg=data.optBoolean("versaoDisponivel")?"Versão publicada: "+data.optString("versionName")+" • instalação automática ainda não habilitada":"Nenhuma versão publicada.";
                runOnUiThread(()->result.setText(msg));
            }catch(Exception e){runOnUiThread(()->result.setText("Não foi possível consultar a API."));}
            finally{if(conn!=null)conn.disconnect();}
        }).start();
    }
    private boolean onHome;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener messageListener=(p,k)->{
        if("received_messages".equals(k)&&signedIn&&onHome)runOnUiThread(()->{if(signedIn&&onHome)home();});
    };
    @Override protected void onStart(){super.onStart();prefs.registerOnSharedPreferenceChangeListener(messageListener);}
    @Override protected void onStop(){backgroundAt=android.os.SystemClock.elapsedRealtime();prefs.unregisterOnSharedPreferenceChangeListener(messageListener);super.onStop();}
    @Override protected void onResume(){super.onResume();long elapsed=backgroundAt<0?0:android.os.SystemClock.elapsedRealtime()-backgroundAt;boolean lock=backgroundAt>=0&&elapsed>=1000L*lockSeconds[Math.max(0,Math.min(3,prefs.getInt("lock_choice",2)))];backgroundAt=-1;if(signedIn&&lock){login();return;}if(signedIn&&onHome)home();else if(signedIn)settings();}
    @Override public void onBackPressed(){if(signedIn)home();else super.onBackPressed();}
}
