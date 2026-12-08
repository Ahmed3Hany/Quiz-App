# Quiz Application

NetBeans ready Java Swing starter project and an empty Microsoft Access database for the supplied ERD.

## Project documentation

The Arabic discussion guide is available at [`docs/Quiz_Application_Documentation_AR.docx`](docs/Quiz_Application_Documentation_AR.docx). It explains the application flow, source packages and key classes, database tables and relationships, security choices, exam timing and grading, setup steps, a presentation walkthrough, and likely discussion questions. It also calls out the later academic-year schema change and the local Access security limitation.

The matching English guide is available at [`docs/Quiz_Application_Documentation_EN.docx`](docs/Quiz_Application_Documentation_EN.docx).

The project discussion presentation is available at [`presentation/Quiz_Application_Presentation_AR_Final.pptx`](presentation/Quiz_Application_Presentation_AR_Final.pptx).

The English discussion presentation is available at [`presentation/Quiz_Application_Presentation_EN_Final.pptx`](presentation/Quiz_Application_Presentation_EN_Final.pptx). Its interface previews are recreated from the running application UI; replace them with raw screenshots if exact screen captures are required.

## Open and run

1. Open this folder in NetBeans with **File → Open Project**. NetBeans can open the Maven `pom.xml` directly.
2. Use JDK 17 or later. Allow Maven to resolve the UCanAccess JDBC dependency on first load.
3. Run `edu.quiz.App` from NetBeans, or run `mvn compile exec:java` from the project directory.
4. The app expects `database/QuizApplication.accdb` under the project root. To select another file, add `-Dquiz.db=absolute-path` to the run VM options.

## Database

The Access database is `database/QuizApplication.accdb`. The reproducible Access DDL is in `database/schema.sql`. It has 12 user tables. Primary keys are Access AutoNumber fields; ERD `INT` references are Access Long Integer. ERD `DECIMAL(6,2)` values use Access Currency (fixed point); `DOUBLE`, `TINYINT`, `BIT` and date types map to Double, Byte, Yes/No and Date/Time. The 500- and 4,000-character text fields use Access Long Text because Access short text fields are limited to 255 characters. ERD does not state nullability or uniqueness, so no extra required-field or unique constraints have been added. Foreign keys are defined from the displayed relationships. The current database has the instructor account requested by the user; other records can be added through the app.

The Instructor entity visibly displays `passwordHash` twice. Access cannot create two columns with the same name, so the database includes it once. Several relationship field labels are clipped in the image; names in the DDL follow the visible generated foreign-key naming convention. These are the two unavoidable interpretations of the image.

The academic-year feature was added at the user's later request, although the original ERD has no year field. It adds `Academic_Year` (Access Byte) to `TB_Subject` and `TB_Students`; all existing rows were left null until their year can be confirmed.

## Libraries

Maven manages UCanAccess (`net.sf.ucanaccess:ucanaccess:5.0.1`) and its JDBC dependencies. No separate JAR copy is needed. The database is opened through `edu.quiz.util.Db`.

## Authentication and roles

Student sign-up stores a salted PBKDF2-HMAC-SHA256 password hash in the existing `TB_Students.passwordHash` column and uses only student table fields. Student login uses `Student_code`; instructor login uses email and the existing `TB_Instructors` table. Prepared statements are used for database authentication and registration.

The application checks duplicates before saving: faculty name; department name within its faculty; subject name within its department; instructor email; and student code and email. These checks stay in application logic so the ERD and Access schema remain unchanged.

The ERD has no Admin entity or role field. Admin accounts are therefore stored outside the Access database in `config/admin.properties`. The application has no public Admin setup or self-registration path: Admin login requires an already provisioned account. Once signed in, an administrator can add, edit, or delete accounts from **Admin → Admin Accounts**. Passwords use salted PBKDF2-HMAC-SHA256 hashes, duplicate emails are rejected, deleting the signed-in account is blocked, and the last administrator cannot be deleted. Copy the file only to trusted administrator installations and keep it out of student distributions and source control. Admins can manage Faculty, Department, Subject, Instructor, and Instructor Subject assignments.

Security boundary: this is a desktop application using a local Access file. Anyone who can modify the client or open/write the `.accdb` file can bypass client-side role checks or inspect database contents. Hiding Admin setup prevents ordinary users from creating an Admin through the app, but it cannot secure a database distributed to untrusted computers. For student-facing deployment where exams and roles must remain protected, place authentication and database access behind a trusted server and distribute the Swing client without the Access file.

## Modules and current scope

Source packages are `dao` (JDBC access, admin CRUD, instructor exam/question/option operations, and student attempts), `security` (password hashing and local admin credentials), `ui` (Swing screens and theme), and `util` (database connection). `TB_Subject.Academic_Year` and `TB_Students.Academic_Year` store years 1–4. Admin assigns subjects to instructors through the existing `TB_Doctors_Subjects` relationship. Instructors can create and manage exams for their assigned, year-classified subjects, manage exam questions and answer options, and can only access records they own. Students choose a year during sign-up; older student records with no year are prompted to choose one at next login. Students see exams for subjects in their department and academic year, including expired exams with an explicit schedule state. Existing subject records with no year must be edited in Admin → Subjects before they can be assigned to an instructor.

Students can select an exam and start or resume an attempt during its scheduled window. The app creates `TB_Exam_Attempts`, saves responses in `Student_Answers`, rechecks the schedule and duration while saving/submitting, and automatically submits at the earlier of the exam end time or attempt duration. The student results list shows score, Pass/Fail, and a percentage grade: below 50% is Fail, 50–74.99% Good, 75–84.99% Very Good, and 85% or more Excellent. An ended exam with no attempt is shown as Absent. Only submitted attempts can be reviewed, and review is read-only. Multiple-choice answers are scored from `TB_Question_Option.Is_Correct`; text responses are saved without automatic marks. Exams configured to shuffle questions use a randomized question order for each session.

The Instructor workspace includes **Student Results**, limited to the instructor's own exams. It lists the eligible students by matching subject department and academic year, shows student name/code, subject, exam, year, score, attendance (Attended/Absent) and grade, and provides filters for result (Pass/Fail/Absent), subject/exam, academic year, and grade. Expired attempts are finalized before the report is loaded. The application does not seed demo data; records already present in the Access file are records entered during this project setup.
