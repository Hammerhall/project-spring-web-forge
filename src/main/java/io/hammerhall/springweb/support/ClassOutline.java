package io.hammerhall.springweb.support;

import java.lang.annotation.Annotation;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.ClassFile;
import java.lang.classfile.attribute.RuntimeVisibleAnnotationsAttribute;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Описание класса закрытого теста. Свою часть приложения — автоконфигурацию — Spring читает не отражением, а из файла
 * класса, а закрытые тесты живут в памяти и файлов не отдают. Поэтому файл собран здесь: имя, предок, интерфейсы, пометки
 * над классом и над методами. Кода в нём нет: сам класс отдаёт загрузчик, который его знает.
 */
final class ClassOutline {

    private ClassOutline() {}

    static String path(Class<?> type) { return type.getName().replace('.', '/') + ".class"; }

    static byte[] of(Class<?> type) {
        return ClassFile.of().build(desc(type), file -> {
            file.withFlags(type.getModifiers() & (ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_ABSTRACT
                    | ClassFile.ACC_INTERFACE) | (type.isInterface() ? 0 : ClassFile.ACC_SUPER));
            if (type.getSuperclass() != null) {
                file.withSuperclass(desc(type.getSuperclass()));
            }
            file.withInterfaceSymbols(Arrays.stream(type.getInterfaces()).map(ClassOutline::desc).toList());
            List<java.lang.classfile.Annotation> marks = marks(type.getDeclaredAnnotations());
            if (!marks.isEmpty()) {
                file.with(RuntimeVisibleAnnotationsAttribute.of(marks));
            }
            for (Method method : type.getDeclaredMethods()) {
                List<java.lang.classfile.Annotation> above = marks(method.getDeclaredAnnotations());
                if (!above.isEmpty()) {
                    MethodTypeDesc shape = MethodTypeDesc.of(desc(method.getReturnType()),
                            Arrays.stream(method.getParameterTypes()).map(ClassOutline::desc).toList());
                    file.withMethod(method.getName(), shape, method.getModifiers(),
                            body -> body.with(RuntimeVisibleAnnotationsAttribute.of(above)));
                }
            }
        });
    }

    private static List<java.lang.classfile.Annotation> marks(Annotation[] annotations) {
        return Arrays.stream(annotations).filter(ClassOutline::visible).map(ClassOutline::mark).toList();
    }

    private static ClassDesc desc(Class<?> type) { return type.describeConstable().orElseThrow(); }

    private static boolean visible(Annotation annotation) {
        Retention retention = annotation.annotationType().getAnnotation(Retention.class);
        return retention != null && retention.value() == RetentionPolicy.RUNTIME;
    }

    private static java.lang.classfile.Annotation mark(Annotation annotation) {
        List<AnnotationElement> elements = new ArrayList<>();
        for (Method element : annotation.annotationType().getDeclaredMethods()) {
            try {
                element.setAccessible(true);
                elements.add(AnnotationElement.of(element.getName(), value(element.invoke(annotation))));
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new IllegalStateException(e);
            }
        }
        return java.lang.classfile.Annotation.of(desc(annotation.annotationType()), elements);
    }

    private static AnnotationValue value(Object value) {
        return switch (value) {
            case Class<?> type -> AnnotationValue.ofClass(desc(type));
            case Enum<?> constant -> AnnotationValue.ofEnum(desc(constant.getDeclaringClass()), constant.name());
            case Annotation nested -> AnnotationValue.ofAnnotation(mark(nested));
            case Object[] many -> AnnotationValue.ofArray(Arrays.stream(many).map(ClassOutline::value).toList());
            default -> AnnotationValue.of(value);              // число, строка, логическое и массивы чисел
        };
    }
}
