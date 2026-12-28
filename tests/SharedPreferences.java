package android.content;
import java.util.*;
public class SharedPreferences {
    private final Map<String,Object> map;
    SharedPreferences(Map<String,Object> m){map=m;}
    public int getInt(String key,int fallback){return (Integer)map.getOrDefault(key,fallback);}
    public boolean getBoolean(String key,boolean fallback){return (Boolean)map.getOrDefault(key,fallback);}
}
