package me.ramazanenescik04.diken.scripting.coerce;

import static java.lang.annotation.ElementType.METHOD;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Bu annotation, Lua'ya aktarırken o method'u lua'ya aktarırmasını engeller.
 * Asla dönüştürülmemesi gereken public methodlar için kullanılabilir.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(METHOD)
public @interface DontCoerce {}
