from pathlib import Path
from docx import Document
from docx.shared import Inches, Pt, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'tmp' / 'pdfs'
OUT.mkdir(parents=True, exist_ok=True)
NAVY = '17365D'
BLUE = '2670D8'
CYAN = '45C3D4'
INK = '20334D'
MUTED = '5F7188'
PALE = 'EAF2FB'
GOLD = 'FFF4DF'

EN = [
    {
        'title': 'Welcome and sign in',
        'intro': 'Use the role-specific sign-in screen that matches your account. The application shows a different workspace for students, instructors, and administrators.',
        'steps': [
            ('Open the application', 'On the Welcome screen, choose Student Login, Instructor Login, or Administrator Login.'),
            ('Student sign-in', 'Enter your Student code and password. New students can choose Create student account.'),
            ('Instructor sign-in', 'Enter the email address and password registered for your instructor account.'),
            ('Administrator sign-in', 'Use the email and password provided for an existing administrator account. There is no public Admin sign-up button.'),
        ],
        'sub': 'Student registration',
        'bullets': [
            'Complete the available fields: full name, student code, email, phone, address, password, department, and academic year.',
            'Choose your department and year (1–4) from the lists. Student code and email must not already belong to another account.',
            'Use a password with at least 10 characters. After account creation, return to Student Login and sign in with your Student code.',
        ],
        'callout': 'The application interface is in English. Your assigned role determines which screens and actions are available.',
    },
    {
        'title': 'Student guide',
        'intro': 'Your dashboard lists exams available to your department and academic year. Exam dates and status remain visible so you can tell whether an exam is upcoming, open, or over.',
        'steps': [
            ('Check the exam row', 'Review the subject, exam title, start and end times, schedule state, attempt status, score, result, and grade.'),
            ('Start or resume', 'Select an exam row and choose Start / resume selected exam. An exam cannot be started before its start time or after it has ended.'),
            ('Answer and submit', 'Choose an option or enter text as the question allows. Responses save automatically. Use Submit exam when finished; the app also finishes the attempt when its deadline is reached.'),
            ('Review a submission', 'Select an exam you submitted and choose Review submitted exam. Review is read-only. A submitted attempt cannot be retaken.'),
        ],
        'sub': 'Scores and grades',
        'bullets': [
            'Attended means an attempt was submitted. If an exam has ended with no attempt, the result is Absent.',
            'Fail: below 50%. Good: 50% to under 75%. Very Good: 75% to under 85%. Excellent: 85% or higher.',
            'Submitted reviews show your answer, the correct answer where supported, and marks awarded. Text answers are saved but are not automatically graded.',
        ],
        'callout': 'The deadline is the earlier of the scheduled exam end and your attempt start time plus the exam duration. Submit before the timer reaches zero.',
    },
    {
        'title': 'Instructor guide',
        'intro': 'Instructors manage exams for subjects assigned to them. The workspace has tabs for Exams, Questions, Answer Options, and Student Results.',
        'steps': [
            ('Check assigned subjects', 'Open Exams and select a subject from the Subject list when creating an exam. If no eligible subject appears, ask an administrator to assign the subject and set its academic year.'),
            ('Create an exam', 'Choose Create exam. Enter the title, select the subject, choose the start date and time, set duration and total marks, then set status and question shuffling. The end time is calculated from the start and duration.'),
            ('Add questions', 'Open Questions, filter by subject and exam, then choose Add question. Enter the question text, type, marks, and order. Select a question row to edit or delete it.'),
            ('Add answer options', 'Open Answer Options, filter by subject and exam, then choose the question. Add or edit its options. A question can have up to four options and only one correct option.'),
        ],
        'sub': 'View student results',
        'bullets': [
            'Open Student Results and refresh the list. It shows student name and code, subject, exam, academic year, score, attendance, result, and grade for your exams.',
            'Use the filters for Result (including Pass, Fail, or Absent), Subject, Exam, Academic year, and Grade.',
            'Only manage content for subjects and exams assigned to your instructor account.',
        ],
        'callout': 'A question option is the selectable answer choice. For text-response questions, students type an answer; those responses are not auto-marked.',
    },
    {
        'title': 'Administrator guide and help',
        'intro': 'The administrator workspace manages academic records represented in the application: Faculty, Department, Subject, Instructors, Instructor Subjects, and Admin Accounts.',
        'steps': [
            ('Create related records in order', 'Add a Faculty before its Departments. Select a Faculty when adding a Department, and select a Department when adding a Subject or Instructor.'),
            ('Assign subjects to instructors', 'Open Instructor Subjects and choose the instructor and subject. For exam creation, the subject must also have an academic year.'),
            ('Manage administrator accounts', 'Use Admin Accounts to add, edit, or delete an account. The active administrator and the last remaining administrator cannot be deleted.'),
            ('Use filters and record actions', 'Use Department and Academic year filters on Subjects, Department on Instructors, and Instructor name on Instructor Subjects. Select a row before editing or deleting it.'),
        ],
        'sub': 'Common issues',
        'bullets': [
            'Invalid sign-in: check you chose the correct role. Students use Student code; instructors and administrators use email.',
            'No exams or subjects: ask the administrator to confirm your department, academic year, subject year, and instructor assignment.',
            'Exam unavailable: confirm the scheduled time. A submitted exam is locked; an ended exam with no attempt is marked Absent.',
            'Admin account not configured: contact the administrator who manages this installation. Admin accounts are not publicly self-created or synchronized between computers.',
        ],
        'callout': 'The Access database is a local file. Keep it and the administrator configuration on trusted computers; a local desktop database is not a protected server.',
    },
]

AR = [
    {
        'title': 'الترحيب وتسجيل الدخول',
        'intro': 'استخدم شاشة الدخول الخاصة بدورك. يعرض البرنامج مساحة عمل مختلفة للطالب والمدرس والمسؤول.',
        'steps': [
            ('افتح البرنامج', 'من شاشة الترحيب اختر Student Login أو Instructor Login أو Administrator Login.'),
            ('دخول الطالب', 'اكتب كود الطالب وكلمة المرور. يمكن للطالب الجديد اختيار Create student account لإنشاء حساب.'),
            ('دخول المدرس', 'اكتب البريد الإلكتروني وكلمة المرور المسجلين لحساب المدرس.'),
            ('دخول المسؤول', 'استخدم البريد الإلكتروني وكلمة المرور لحساب مسؤول موجود ومُعد مسبقًا. لا يوجد تسجيل مسؤول متاح للعامة.'),
        ],
        'sub': 'تسجيل الطالب',
        'bullets': [
            'أكمل الحقول المتاحة: الاسم الكامل، كود الطالب، البريد الإلكتروني، الهاتف، العنوان، كلمة المرور، القسم، والسنة الدراسية.',
            'اختر القسم والسنة (من 1 إلى 4) من القوائم. يجب ألا يكون كود الطالب أو البريد الإلكتروني مستخدمًا في حساب آخر.',
            'استخدم كلمة مرور لا تقل عن 10 أحرف. بعد إنشاء الحساب، ارجع إلى Student Login وسجّل الدخول بكود الطالب.',
        ],
        'callout': 'واجهة البرنامج باللغة الإنجليزية. الدور الذي تسجل به يحدد الشاشات والإجراءات المتاحة لك.',
    },
    {
        'title': 'دليل الطالب',
        'intro': 'تعرض لوحة الطالب الامتحانات المتاحة لقسمك وسنتك الدراسية. وتظل المواعيد والحالة ظاهرة لتعرف إن كان الامتحان قادمًا أو متاحًا أو انتهى.',
        'steps': [
            ('راجع صف الامتحان', 'تحقق من المادة واسم الامتحان وموعدي البداية والنهاية وحالة الجدول وحالة المحاولة والدرجة والنتيجة والتقدير.'),
            ('ابدأ أو استكمل', 'حدد صف الامتحان واضغط Start / resume selected exam. لا يمكن بدء الامتحان قبل موعده أو بعد انتهائه.'),
            ('أجب وسلّم', 'اختر إجابة أو اكتب نصًا حسب نوع السؤال. تُحفظ الإجابات تلقائيًا. اضغط Submit exam عند الانتهاء؛ وينهي البرنامج المحاولة أيضًا عند حلول الموعد النهائي.'),
            ('راجع الامتحان المسلّم', 'حدد امتحانًا سلّمته واضغط Review submitted exam. المراجعة للقراءة فقط، ولا يمكن إعادة امتحان تم تسليمه.'),
        ],
        'sub': 'الدرجات والتقديرات',
        'bullets': [
            'Attended تعني أن محاولة الامتحان تم تسليمها. إذا انتهى الامتحان ولم تبدأه، تظهر النتيجة Absent.',
            'Fail: أقل من 50%. Good: من 50% إلى أقل من 75%. Very Good: من 75% إلى أقل من 85%. Excellent: 85% أو أكثر.',
            'تعرض مراجعة الامتحان المسلّم إجابتك والإجابة الصحيحة عند توفرها والدرجات. الإجابات النصية تُحفظ لكنها لا تُصحح تلقائيًا.',
        ],
        'callout': 'الموعد النهائي هو الأقرب بين نهاية الامتحان ووقت بدء محاولتك مضافًا إليه زمن الامتحان. سلّم قبل انتهاء المؤقت.',
    },
    {
        'title': 'دليل المدرس',
        'intro': 'يدير المدرس الامتحانات الخاصة بالمواد المسندة إليه. تتضمن مساحة العمل تبويبات Exams وQuestions وAnswer Options وStudent Results.',
        'steps': [
            ('تحقق من المواد المسندة', 'افتح Exams واختر المادة من قائمة Subject عند إنشاء امتحان. إذا لم تظهر مادة مناسبة، اطلب من المسؤول إسنادها وتحديد سنتها الدراسية.'),
            ('أنشئ امتحانًا', 'اختر Create exam. اكتب الاسم، وحدد المادة وموعد البداية، ثم حدد المدة والدرجة الكلية والحالة وخيار خلط الأسئلة. يحسب البرنامج موعد النهاية من البداية والمدة.'),
            ('أضف الأسئلة', 'افتح Questions، وحدد المادة والامتحان من الفلاتر، ثم اختر Add question. أدخل نص السؤال ونوعه ودرجته وترتيبه. حدد سؤالًا لتعديله أو حذفه.'),
            ('أضف الاختيارات', 'افتح Answer Options، وحدد المادة والامتحان ثم السؤال. أضف الاختيارات أو عدّلها. الحد الأقصى أربعة اختيارات للسؤال، واختيار واحد صحيح فقط.'),
        ],
        'sub': 'عرض نتائج الطلاب',
        'bullets': [
            'افتح Student Results وحدّث القائمة. تعرض اسم الطالب وكوده والمادة والامتحان والسنة والدرجة والحضور والنتيجة والتقدير لامتحاناتك.',
            'استخدم فلاتر Result (ومنها Pass وFail وAbsent) وSubject وExam وAcademic year وGrade.',
            'يمكنك إدارة محتوى المواد والامتحانات المسندة إلى حساب المدرس فقط.',
        ],
        'callout': 'اختيار السؤال هو إجابة يمكن للطالب تحديدها. في أسئلة الإجابة النصية يكتب الطالب إجابته، ولا يصححها البرنامج تلقائيًا.',
    },
    {
        'title': 'دليل المسؤول والمساعدة',
        'intro': 'تدير مساحة المسؤول السجلات الأكاديمية الموجودة في البرنامج: Faculty وDepartment وSubject وInstructors وInstructor Subjects وAdmin Accounts.',
        'steps': [
            ('أضف السجلات بالترتيب', 'أضف Faculty قبل الأقسام التابعة لها. عند إضافة Department اختر الكلية، وعند إضافة Subject أو Instructor اختر القسم.'),
            ('أسند المواد للمدرسين', 'افتح Instructor Subjects وحدد المدرس والمادة. يجب أن تكون السنة الدراسية للمادة محددة أيضًا حتى يتمكن المدرس من إنشاء امتحان.'),
            ('أدر حسابات المسؤول', 'استخدم Admin Accounts لإضافة حساب أو تعديله أو حذفه. لا يمكن حذف حساب المسؤول الحالي أو آخر حساب مسؤول متبقٍ.'),
            ('استخدم الفلاتر والإجراءات', 'توجد فلاتر Department وAcademic year في Subjects، وDepartment في Instructors، واسم المدرس في Instructor Subjects. حدد صفًا قبل التعديل أو الحذف.'),
        ],
        'sub': 'حل المشكلات الشائعة',
        'bullets': [
            'تعذر الدخول: تأكد من اختيار الدور الصحيح. الطالب يستخدم كود الطالب، والمدرس والمسؤول يستخدمان البريد الإلكتروني.',
            'لا توجد امتحانات أو مواد: اطلب من المسؤول التأكد من القسم والسنة الدراسية وسنة المادة وإسنادها للمدرس.',
            'الامتحان غير متاح: تحقق من موعده. الامتحان المسلّم مغلق، والامتحان المنتهي بلا محاولة يظهر Absent.',
            'حساب المسؤول غير مُعد: تواصل مع مسؤول هذا الجهاز. لا يمكن إنشاء حساب مسؤول ذاتيًا، ولا تنتقل الحسابات تلقائيًا بين الأجهزة.',
        ],
        'callout': 'قاعدة Access ملف محلي. احتفظ بها وبإعدادات المسؤول على أجهزة موثوقة؛ قاعدة سطح المكتب المحلية ليست خادمًا محميًا.',
    },
]

def set_cell_shading(cell, fill):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement('w:shd'); shd.set(qn('w:fill'), fill); tcPr.append(shd)

def set_font(run, family, size=None, color=None, bold=None, rtl=False):
    run.font.name = family
    rPr = run._element.get_or_add_rPr()
    rFonts = rPr.rFonts
    if rFonts is None:
        rFonts = OxmlElement('w:rFonts'); rPr.insert(0, rFonts)
    for attr in ('ascii','hAnsi','cs','eastAsia'):
        rFonts.set(qn('w:'+attr), family)
    if size is not None: run.font.size = Pt(size)
    if color: run.font.color.rgb = RGBColor.from_string(color)
    if bold is not None: run.bold = bold
    if rtl:
        if rPr.find(qn('w:rtl')) is None: rPr.append(OxmlElement('w:rtl'))
        lang = OxmlElement('w:lang'); lang.set(qn('w:val'), 'ar-SA'); lang.set(qn('w:bidi'), 'ar-SA'); rPr.append(lang)

def set_para_rtl(p, rtl):
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT if rtl else WD_ALIGN_PARAGRAPH.LEFT
    pPr = p._p.get_or_add_pPr()
    bidi = pPr.find(qn('w:bidi'))
    if rtl and bidi is None: pPr.append(OxmlElement('w:bidi'))
    elif not rtl and bidi is not None: pPr.remove(bidi)

def add_run(p, text, family, size, color=INK, bold=False, rtl=False):
    r=p.add_run(text); set_font(r,family,size,color,bold,rtl); return r

def add_p(doc, text, family, rtl, size=10.5, color=INK, bold=False, after=4, style=None):
    p=doc.add_paragraph(style=style); set_para_rtl(p,rtl); p.paragraph_format.space_after=Pt(after); p.paragraph_format.line_spacing=1.12
    add_run(p,text,family,size,color,bold,rtl); return p

def add_step(doc, num, title, body, family, rtl):
    p=doc.add_paragraph(); set_para_rtl(p,rtl); p.paragraph_format.space_after=Pt(6); p.paragraph_format.line_spacing=1.1
    marker = f'{num}. ' if not rtl else f'{num}۔ '
    add_run(p,marker,family,10.5,BLUE,True,rtl)
    add_run(p,title + '  ',family,10.5,NAVY,True,rtl)
    add_run(p,body,family,10.2,INK,False,rtl)

def add_bullet(doc, text, family, rtl):
    p=doc.add_paragraph(style='List Bullet'); set_para_rtl(p,rtl); p.paragraph_format.space_after=Pt(4); p.paragraph_format.line_spacing=1.1
    p.paragraph_format.left_indent=Inches(0) if rtl else Inches(.22)
    p.paragraph_format.right_indent=Inches(.22) if rtl else Inches(0)
    add_run(p,text,family,10.3,INK,False,rtl)

def add_callout(doc,text,family,rtl):
    tbl=doc.add_table(rows=1,cols=1); tbl.autofit=False; tbl.columns[0].width=Inches(6.9)
    cell=tbl.cell(0,0); cell.width=Inches(6.9); cell.vertical_alignment=WD_CELL_VERTICAL_ALIGNMENT.CENTER; set_cell_shading(cell,PALE)
    p=cell.paragraphs[0]; set_para_rtl(p,rtl); p.paragraph_format.space_after=Pt(2); p.paragraph_format.space_before=Pt(2)
    add_run(p,text,family,9.5,NAVY,True,rtl)
    doc.add_paragraph().paragraph_format.space_after=Pt(0)

def add_page_heading(doc,title,intro,family,rtl,page):
    p=doc.add_paragraph(); set_para_rtl(p,rtl); p.paragraph_format.space_after=Pt(2)
    add_run(p,f'USER MANUAL  /  {page:02d}' if not rtl else f'دليل المستخدم  /  {page:02d}',family,8.5,BLUE,True,rtl)
    p=doc.add_paragraph(); set_para_rtl(p,rtl); p.paragraph_format.space_after=Pt(5); p.paragraph_format.keep_with_next=True
    add_run(p,title,family,21,NAVY,True,rtl)
    add_p(doc,intro,family,rtl,10.6,MUTED,False,8)

def add_page_footer(section, family, rtl):
    f=section.footer
    p=f.paragraphs[0]; set_para_rtl(p,rtl); p.paragraph_format.space_before=Pt(4)
    add_run(p,'Quiz Application  |  User Manual' if not rtl else 'Quiz Application  |  دليل المستخدم',family,8,MUTED,False,rtl)
    # Right-aligned page field after a tab stop.
    p.add_run('\t')
    fld=OxmlElement('w:fldSimple'); fld.set(qn('w:instr'),'PAGE'); p._p.append(fld)

def create_manual(pages, lang):
    rtl=lang=='ar'; family='Tahoma' if rtl else 'Arial'
    doc=Document(); section=doc.sections[0]; section.page_width=Inches(8.27); section.page_height=Inches(11.69)
    section.top_margin=Inches(.62); section.bottom_margin=Inches(.62); section.left_margin=Inches(.72); section.right_margin=Inches(.72)
    section.header_distance=Inches(.3); section.footer_distance=Inches(.3)
    # Quiet running header.
    hp=section.header.paragraphs[0]; set_para_rtl(hp,rtl)
    add_run(hp,'QUIZ APPLICATION' if not rtl else 'نظام الاختبارات',family,8.5,BLUE,True,rtl)
    for i,page in enumerate(pages):
        if i: doc.add_page_break()
        add_page_heading(doc,page['title'],page['intro'],family,rtl,i+1)
        for j,(title,body) in enumerate(page['steps'],1): add_step(doc,j,title,body,family,rtl)
        # Subsection heading
        p=doc.add_paragraph(); set_para_rtl(p,rtl); p.paragraph_format.space_before=Pt(4); p.paragraph_format.space_after=Pt(4); p.paragraph_format.keep_with_next=True
        add_run(p,page['sub'],family,13,NAVY,True,rtl)
        for item in page['bullets']: add_bullet(doc,item,family,rtl)
        add_callout(doc,page['callout'],family,rtl)
    add_page_footer(section,family,rtl)
    # Document properties
    doc.core_properties.title='دليل مستخدم Quiz Application' if rtl else 'Quiz Application User Manual'
    doc.core_properties.subject='Student, Instructor, and Administrator workflows' if not rtl else 'شرح استخدام النظام للطالب والمدرس والمسؤول'
    path=OUT/('Quiz_Application_User_Manual_AR.docx' if rtl else 'Quiz_Application_User_Manual_EN.docx')
    doc.save(path); return path

if __name__=='__main__':
    print(create_manual(EN,'en'))
    print(create_manual(AR,'ar'))
