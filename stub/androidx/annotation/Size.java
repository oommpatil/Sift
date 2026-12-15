package androidx.annotation; public @interface Size { long value() default 0; long min() default 0; long max() default 0; long multiple() default 0; }
