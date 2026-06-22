package com.failprooftech.i18n;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Loads user-visible strings from locale property bundles on the classpath.
 */
public final class Messages
{

    private static final String BUNDLE_BASE = "locales.messages";

    private static ResourceBundle bundle = loadBundle("en");
    private static String languageCode = "en";

    /** Prevents instantiation of this utility class. */
    private Messages()
    {
    }

    /**
     * Activates the given language code and reloads the message bundle.
     *
     * @param code language code such as {@code en}
     */
    public static void setLanguage(String code)
    {
        languageCode = code == null || code.isBlank() ? "en" : code;
        bundle = loadBundle(languageCode);
    }

    /**
     * Returns the active language code.
     *
     * @return current language code
     */
    public static String languageCode()
    {
        return languageCode;
    }

    /**
     * Returns a localized string for the given key.
     *
     * @param key message key
     * @return localized text, or {@code !key!} if missing
     */
    public static String get(String key)
    {
        try
        {
            return bundle.getString(key);
        }
        catch (MissingResourceException ex)
        {
            return "!" + key + "!";
        }
    }

    /**
     * Returns a localized string formatted with {@link String#format(String, Object...)}.
     *
     * @param key  message key
     * @param args format arguments
     * @return formatted localized text
     */
    public static String format(String key, Object... args)
    {
        return String.format(get(key), args);
    }

    /** Loads the message bundle for {@code code}, falling back to English. */
    private static ResourceBundle loadBundle(String code)
    {
        Locale locale = Locale.forLanguageTag(code);
        try
        {
            return ResourceBundle.getBundle(BUNDLE_BASE, locale);
        }
        catch (MissingResourceException ex)
        {
            return ResourceBundle.getBundle(BUNDLE_BASE, Locale.ENGLISH);
        }
    }
}
