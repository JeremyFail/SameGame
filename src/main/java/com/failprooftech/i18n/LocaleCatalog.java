package com.failprooftech.i18n;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Lists locale bundles shipped with the application.
 * <p>
 * To add a translation, include {@code locales/messages_xx.properties} and add
 * an entry to {@code locales/languages.properties}.
 * </p>
 */
public final class LocaleCatalog
{

    /** Prevents instantiation of this utility class. */
    private LocaleCatalog()
    {
    }

    /**
     * Returns available language codes mapped to display names.
     *
     * @return ordered map of language code to label
     */
    public static Map<String, String> availableLanguages()
    {
        LinkedHashMap<String, String> languages = new LinkedHashMap<>();
        try (InputStream in = LocaleCatalog.class.getResourceAsStream("/locales/languages.properties"))
        {
            if (in == null)
            {
                languages.put("en", "English");
                return languages;
            }
            Properties props = new Properties();
            props.load(in);
            for (String key : props.stringPropertyNames())
            {
                languages.put(key, props.getProperty(key));
            }
        }
        catch (Exception ex)
        {
            languages.put("en", "English");
        }
        return languages;
    }
}
