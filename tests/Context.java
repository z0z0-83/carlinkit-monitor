package android.content;
import java.util.*;

// Минимальная модель настроек для теста Options на обычной JVM.
public class Context {
    public final Map<String,Object> stored=new HashMap<>();
    public int uiMode=32;
    public Context getResources(){return this;}
    public Context getConfiguration(){return this;}
    public SharedPreferences getSharedPreferences(String name,int mode){return new SharedPreferences(stored);}
}
