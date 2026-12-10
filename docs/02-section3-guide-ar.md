# شرح القسم الثالث - Booking Lifecycle & Operations

## نقطة البداية

المشروع مبني على كود التيم ليد، وليس على legacy-hotel الموجود بملف الدكتور.
نستخدم Booking وRoom وGuest والمستودعات الموجودة نفسها، دون نسخ بديلة.
ملف 01-integration-analysis.md يشرح التواقيع الأصلية والتغييرات المشتركة اللازمة.

ابدأ القراءة بهذا الترتيب: BookingState، ثم PendingState وConfirmedState، ثم
BookingService، ثم BookingEvents والـObservers، ثم BookingCommand وCommandHistory،
وأخيراً HousekeepingService وMain.

## State Pattern

المشكلة: لو وضعنا شروطاً متكررة على status في كل عملية، يصير من السهل السماح
بعملية غير صحيحة أو نسيان تحديث حالة عند إضافة عملية جديدة.

التطبيق: BookingState يعرف العمليات الأساسية. التنفيذ الافتراضي يرفض العملية
باستثناء InvalidStateTransitionException. كل State يفتح فقط العمليات المسموحة له.
BookingStates يسجل الحالات في Map، وBookingService يختار الكائن من الحالة الحالية
ويستدعيه، دون switch أو سلسلة if/else على أنواع الحالات.

| الحالة | العمليات المسموحة |
| --- | --- |
| PENDING | pay إلى CONFIRMED، cancel إلى CANCELLED |
| CONFIRMED | checkIn، cancel، markNoShow |
| CHECKED_IN | checkOut |
| CHECKED_OUT / CANCELLED / NO_SHOW | لا انتقالات عادية أخرى |

الـState يقرر صلاحية الانتقال. الـService يتحقق من البيانات المحيطة: تاريخ اليوم
من Clock، نظافة الغرفة، تعارض المواعيد، ونجاح الدفع. لذلك CONFIRMED يسمح مبدئياً
بـcheckIn، لكن التنفيذ لا يتم إلا في يوم الوصول وغرفة AVAILABLE.

بدون النمط: سنكرر شروط PENDING وCONFIRMED وغيرها داخل pay وcancel وcheckIn.
الميزة: كل حالة لها مسؤولية واضحة. الكلفة: عدد ملفات أكثر وضرورة تسجيل كل State.
الرسم: uml/01-state.puml.

## Observer Pattern

المشكلة: لا نريد أن يعرف الحجز كيف يرسل البريد وSMS أو يسجل الأحداث.

التطبيق: BookingService ينشر BookingEvent غير قابل للتعديل. BookingEvents يبلغ
BookingObserver implementations: EmailObserver وSmsObserver وHousekeepingObserver
وAuditLog. SmsObserver يفحص Guest.hasPhone() قبل الإرسال.

مهام التنظيف تُنشأ ضمن عملية checkout نفسها حتى لا يعتمد اتساق البيانات على
نجاح إرسال الإشعار. HousekeepingObserver يخبر الطاقم أن قائمة المهام تغيرت،
بما في ذلك عند Undo/Redo للـcheckout. فشل النقل يُسجل ولا يلغي دفعة ناجحة.
في النسخة الحالية الإرسال مطبوع في الكونسول؛ لا يتم إرسال رسائل فعلية.

بدون النمط: كل عملية ستحتاج استدعاء البريد وSMS والتدقيق يدوياً.
الميزة: نضيف جهة استماع من Main دون تغيير منطق الحجز.
الكلفة: يجب تحديد ترتيب الأحداث وسياسة التعامل مع فشل المستمعين.
الرسم: uml/02-observer.puml.

## Command Pattern وUndo/Redo

المشكلة: موظف الاستقبال قد ينفذ إنشاء حجز أو check-in أو checkout أو إلغاء بالخطأ.

التطبيق: CreateBookingCommand وCheckInCommand وCheckOutCommand وCancelBookingCommand
ترث BookingCommand. عند execute نحفظ BookingSnapshot قبل العملية وبعدها.
CommandHistory يحتفظ بمكدسين: undo وredo. لا ننقل الأمر بينهما إلا بعد نجاحه.
أي أمر جديد ناجح يمسح redo؛ الأمر الفاشل لا يمسحه.

Undo للـcheckout يرجع CHECKED_IN وOCCUPIED ويزيل مهمة التنظيف الخاصة بالحجز.
Redo يرجع CHECKED_OUT وDIRTY ويعيد المهمة نفسها دون تكرار دفع أو استرجاع أموال.
Undo للإنشاء يحذف الحجز من المستودع؛ Redo يعيد نفس كائن Booking.

قبل الاسترجاع نقارن الحالة الحالية باللقطة المتوقعة. إذا كانت الغرفة نُظفت،
أو جرى دفع بعد أمر الإنشاء، أو حُجزت المواعيد لحجز آخر، نرفض الاسترجاع مع تفسير.
هذا يحمي العمليات الأحدث من أن تُمسح بالخطأ.
إذا رجع RefundReceipt بمبلغ موجب فهذا يعني أن الأموال استُرجعت فعلاً، ونرفض
Undo الإلغاء. المبلغ صفر لا يضع هذا الحاجز.

بدون النمط: ستتوزع البيانات اللازمة للتراجع في واجهة المستخدم وتصبح الأوامر
المتعددة صعبة التتبع. الميزة: تاريخ عمليات واضح وقابل للاختبار.
الكلفة: تخزين لقطات في الذاكرة، والتعامل الصريح مع التعارضات والعمليات المالية.
الرسم: uml/03-command-housekeeping.puml.

## تجربة عملية في IntelliJ

شغّل HotelHub Demo Date بتاريخ 2027-03-10، ثم اختر Receptionist:

1. أنشئ الحجز 1 لغرفة 101 من 2027-03-10 إلى 2027-03-13.
2. أدخل بيانات الضيف وسعراً جاهزاً مثل 174.00. هذا إدخال تجريبي وليس حاسبة أسعار.
3. نفذ Pay، ثم Check in، ثم Check out.
4. اعرض الحجوزات: CHECKED_OUT. اعرض الغرف: 101 DIRTY.
5. اعرض مهام Housekeeping: توجد مهمة للحجز 1.
6. نفذ Undo: الحجز CHECKED_IN والغرفة OCCUPIED والمهمة محذوفة.
7. نفذ Redo: يعود checkout والمهمة.
8. أكمل المهمة من Housekeeping: الغرفة AVAILABLE والمهمة completed.
9. اعرض Audit Log وشغّل Run Section 3 acceptance scenarios.

## أسئلة لازم تقدر تجاوب عليها

- لماذا DateRange.overlaps يسمح بحجز يبدأ يوم مغادرة الحجز السابق؟
  لأن الفترة [checkIn, checkOut) لا تشمل يوم الخروج.
- لماذا لا تتغير حالة الحجز عند رفض الدفع؟ لأننا نطلب إيصال نجاح قبل الانتقال.
- لماذا نمرر PaymentReceipt الأصلي للـrefund؟ حتى لا يتأثر بمزود الدفع الحالي.
- لماذا نستعمل Clock؟ لإعادة تجربة تواريخ الوصول والإلغاء بدقة في الاختبارات.
- لماذا لا ينفذ Redo عملية دفع جديدة؟ لأنه يستعيد الأثر المحلي لأمر قابل للتراجع.
- لماذا نرفض Undo بعد تنظيف الغرفة؟ لأن حالة النظام تغيّرت خارج الأمر الأصلي.
- أين SOLID؟ كل خدمة ذات مسؤولية، والدفع والإشعارات والمستودعات عبر واجهات
  محقونة بالـconstructor، مع إضافة States وObservers دون شروط على الأنواع.

لا تحفظ الشرح فقط: ضع breakpoint داخل BookingService.checkOut وBookingCommand.undo
وتتبع قيم BookingSnapshot ومكدسي CommandHistory. راجع مساهمة الذكاء الاصطناعي
المدونة في الملف 04 قبل استعمال الكود في التسليم.
