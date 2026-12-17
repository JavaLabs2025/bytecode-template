https://habr.com/ru/articles/750028/
https://www.baeldung.com/java-asm
https://docs.oracle.com/javase/specs/jvms/se8/html/jvms-6.html

Assignments A
Opcode	Hex	Описание
ISTORE	0x36	Сохранить int в локальную переменную
LSTORE	0x37	Сохранить long в локальную переменную
FSTORE	0x38	Сохранить float в локальную переменную
DSTORE	0x39	Сохранить double в локальную переменную
ASTORE	0x3A	Сохранить reference в локальную переменную
IINC	0x84	Увеличить локальную int-переменную на константу

Branches B
Opcode	Hex	Описание
INVOKEVIRTUAL	0xB6	Вызов виртуального метода
INVOKESPECIAL	0xB7	Вызов специального метода (конструкторы, private, super)
INVOKESTATIC	0xB8	Вызов статического метода
INVOKEINTERFACE	0xB9	Вызов интерфейсного метода
INVOKEDYNAMIC	0xBA	Динамический вызов (lambda, string concat и т.п.)

Conditions C
Opcode	Hex	Описание
IFEQ	0x99	Переход, если == 0
IFNE	0x9A	Переход, если != 0
IFLT	0x9B	Переход, если < 0
IFGE	0x9C	Переход, если >= 0
IFGT	0x9D	Переход, если > 0
IFLE	0x9E	Переход, если <= 0
IF_ICMPEQ	0x9F	Сравнение int: ==
IF_ICMPNE	0xA0	Сравнение int: !=
IF_ICMPLT	0xA1	Сравнение int: <
IF_ICMPGE	0xA2	Сравнение int: >=
IF_ICMPGT	0xA3	Сравнение int: >
IF_ICMPLE	0xA4	Сравнение int: <=
IF_ACMPEQ	0xA5	Сравнение reference: ==
IF_ACMPNE	0xA6	Сравнение reference: !=
IFNULL	0xC6	Переход, если reference == null
IFNONNULL	0xC7	Переход, если reference != null

Switch
Opcode	Hex	Описание
TABLESWITCH	0xAA	Табличный switch (плотный диапазон)
LOOKUPSWITCH	0xAB	Switch по парам ключ-адрес

#flagsMask() возвращает 16-битную битовую маску (unsigned short, диапазон [0, 0xFFFF]), представляющую все флаги доступа класса, метода или поля.
Флаги класса (Class)
Флаг	Значение
ACC_PUBLIC	0x0001
ACC_FINAL	0x0010
ACC_SUPER	0x0020
ACC_INTERFACE	0x0200
ACC_ABSTRACT	0x0400
ACC_SYNTHETIC	0x1000
ACC_ANNOTATION	0x2000
ACC_ENUM	0x4000
ACC_MODULE	0x8000

Флаги поля (Field)
Флаг	Значение
ACC_PUBLIC	0x0001
ACC_PRIVATE	0x0002
ACC_PROTECTED	0x0004
ACC_STATIC	0x0008
ACC_FINAL	0x0010
ACC_VOLATILE	0x0040
ACC_TRANSIENT	0x0080
ACC_SYNTHETIC	0x1000
ACC_ENUM	0x4000

Флаги метода (Method)
Флаг	Значение
ACC_PUBLIC	0x0001
ACC_PRIVATE	0x0002
ACC_PROTECTED	0x0004
ACC_STATIC	0x0008
ACC_FINAL	0x0010
ACC_SYNCHRONIZED	0x0020
ACC_BRIDGE	0x0040
ACC_VARARGS	0x0080
ACC_NATIVE	0x0100
ACC_ABSTRACT	0x0400
ACC_STRICT	0x0800
ACC_SYNTHETIC	0x1000