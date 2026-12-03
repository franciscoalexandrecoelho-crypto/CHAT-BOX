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
        label("Login compartilhado, biometria e recuperação de senha ainda não estão habilitados.");
    }
    private void home() {
        if(!signedIn){login();return;}
        screen(prefs.getString("company","Chat Box"));
        label("Conversas       Contatos");
        label("Nenhuma conversa sincronizada. Integração WhatsApp ainda pendente.");
        button("Configurações",this::settings);
        button("Testar comunicação com a API",()->check("status"));
        button("Verificar atualização",()->check("versao"));
        button("Sair",this::login);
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
        TextView symbol=txt(icon,22,0xff4f91f7,true);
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
        toggle("●","Ativar / desativar","Preferência local • integração ainda não conectada",prefix+"_enabled",!prefs.getString(key,"").isEmpty());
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
    private void settings() {
        if(!signedIn){login();return;}
        boolean dark=prefs.getBoolean("dark",false);
        bg=dark?0xff0b1321:0xfff2f5f9;panel=dark?0xff131e2e:Color.WHITE;
        fg=dark?0xfff2f5fb:0xff172333;muted=dark?0xffa0afc1:0xff58687b;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(bg);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(16),dp(18),dp(16),dp(16));
        scroll.addView(page);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        TextView title=txt("Configurações",28,fg,true);title.setPadding(0,0,0,dp(18));page.addView(title);
        group("");item("▦","Aplicativo","Versão 0.2.0 (2)");
        Button update=new Button(this);update.setAllCaps(false);update.setText("↻  Verificar atualização");update.setTextColor(0xff081729);
        update.setBackground(rounded(0xff4c8ef7,24));section.addView(update,new LinearLayout.LayoutParams(-1,dp(46)));
        update.setOnClickListener(v->check("versao"));
        group("WhatsApp");
        whatsapp("WhatsApp normal","personal");whatsapp("WhatsApp Business","business");
        group("Respostas automáticas");
        toggle("↪","Redirecionamento automático","Preferência local • envio ainda indisponível","auto_enabled",true);
        action("✉","Mensagem automática",prefs.getString("auto_message","Configurar mensagem de atendimento"),()->editSetting("Mensagem automática","auto_message","Olá! Entre em contato com nossa empresa.",false));
        action("☎","Número para atendimento",number("business_number"),()->editSetting("Número da empresa","business_number","+55 DDD número",true));
        group("Segurança e acesso");
        action("⚿","Acesso por digital","Ainda não implementado",()->toast("Biometria ainda não disponível nesta versão."));
        action("◉","Reconhecimento facial","Ainda não implementado",()->toast("Reconhecimento facial ainda não disponível."));
        action("◷","Tempo para bloquear","Ainda não implementado",()->toast("Bloqueio automático ainda não disponível."));
        action("⚙","Alterar usuário e senha","Acesso local",this::changeCredentials);
        action("↪","Sair da conta","Encerra a sessão deste aparelho",this::login);
        group("Aparência");
        String[] themes={"Tema do celular","Claro","Escuro"};
        action("◐","Tema do aplicativo",themes[prefs.getInt("theme",dark?2:1)],this::themePicker);
        group("Empresa");
        action("▣","Nome da empresa",prefs.getString("company","Chat Box"),()->editSetting("Nome da empresa","company","Chat Box",false));
        action("▧","Foto da empresa","Ainda não implementada",()->toast("Cadastro de foto ainda não disponível."));
        group("Funcionários");
        action("♟","Gerenciar funcionários","Cadastro compartilhado ainda pendente",()->toast("Integração de funcionários ainda não disponível."));
        group("");action("ⓘ","Sobre","Versão 0.2.0 • protótipo Android",()->new android.app.AlertDialog.Builder(this).setTitle("Chat Box 0.2.0").setMessage("Configurações locais. Integração real com WhatsApp e banco de dados compartilhado ainda pendentes.").setPositiveButton("OK",null).show());
        action("↻","Testar comunicação","Consultar status do Apps Script",()->check("status"));
        LinearLayout nav=new LinearLayout(this);nav.setGravity(android.view.Gravity.CENTER);nav.setBackgroundColor(panel);
        TextView chat=txt("▣  Conversas",15,muted,true),settings=txt("⚙  Ajustes",15,0xff4f91f7,true);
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
    @Override public void onBackPressed(){if(signedIn)home();else super.onBackPressed();}
}
