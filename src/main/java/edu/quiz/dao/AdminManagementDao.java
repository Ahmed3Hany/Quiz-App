package edu.quiz.dao;

import edu.quiz.security.Passwords;
import edu.quiz.util.Db;
import java.sql.*;
import java.util.*;

/** Admin CRUD is limited to entities and columns present in the ERD. */
public final class AdminManagementDao {
    public record Field(String column, String label, boolean secret, boolean numeric,
            String lookupTable, String lookupKey, String lookupLabel) {
        public Field(String column, String label, boolean secret, boolean numeric) {
            this(column,label,secret,numeric,null,null,null);
        }
        public boolean isLookup(){return lookupTable!=null;}
    }
    public record Entity(String table, String label, String key, List<Field> fields) {}
    public record Row(int id, Map<String,String> values) {}
    public record Choice(int id,String label) { @Override public String toString(){return label;} }
    private record UniqueRule(List<String> columns, Set<String> textColumns, String message) {}

    private static final List<Entity> ENTITIES = List.of(
        new Entity("TB_Faculty","Faculties","faculty_id",List.of(new Field("name","Faculty name",false,false))),
        new Entity("TB_Department","Departments","department_id",List.of(new Field("name","Department name",false,false),new Field("faculty_faculty_id","Faculty",false,true,"TB_Faculty","faculty_id","name"))),
        new Entity("TB_Subject","Subjects","idSubject",List.of(new Field("name","Subject name",false,false),new Field("Departments_department_id","Department",false,true,"TB_Department","department_id","name"),new Field("Academic_Year","Academic year",false,true))),
        new Entity("TB_Instructors","Instructors","Doctor_Id",List.of(new Field("name","Instructor name",false,false),new Field("email","Email",false,false),new Field("passwordHash","Set password",true,false),new Field("phone","Phone",false,false),new Field("Departments_department_id","Department",false,true,"TB_Department","department_id","name"))),
        new Entity("TB_Doctors_Subjects","Instructor Subjects","Subject_Doctor_ID",List.of(new Field("Doctors_Doctor_Id","Instructor",false,true,"TB_Instructors","Doctor_Id","name"),new Field("Subject_idSubject","Subject",false,true,"TB_Subject","idSubject","name")))
    );
    private static final Map<String,UniqueRule> UNIQUE_RULES=Map.of(
        "TB_Faculty",new UniqueRule(List.of("name"),Set.of("name"),"A faculty with this name already exists."),
        "TB_Department",new UniqueRule(List.of("name","faculty_faculty_id"),Set.of("name"),"A department with this name already exists in the selected faculty."),
        "TB_Subject",new UniqueRule(List.of("name","Departments_department_id","Academic_Year"),Set.of("name"),"A subject with this name already exists in the selected department and year."),
        "TB_Instructors",new UniqueRule(List.of("email"),Set.of("email"),"An instructor with this email already exists."),
        "TB_Doctors_Subjects",new UniqueRule(List.of("Doctors_Doctor_Id","Subject_idSubject"),Set.of(),"This subject is already assigned to this instructor.")
    );
    public List<Entity> entities(){return ENTITIES;}
    public List<Choice> choices(Field field) throws SQLException {
        if(!field.isLookup()) return List.of();
        String sql;
        if("TB_Department".equals(field.lookupTable())) {
            sql="SELECT d.department_id, d.name & ' / ' & f.name FROM TB_Department AS d LEFT JOIN TB_Faculty AS f ON d.faculty_faculty_id=f.faculty_id ORDER BY d.name";
        } else if("TB_Subject".equals(field.lookupTable())) {
            sql="SELECT s.idSubject,s.name,s.Academic_Year,d.name FROM TB_Subject AS s LEFT JOIN TB_Department AS d ON s.Departments_department_id=d.department_id WHERE s.Academic_Year BETWEEN 1 AND 4 ORDER BY s.name,s.Academic_Year,d.name";
            List<Choice> subjectChoices=new ArrayList<>();
            try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement(sql);ResultSet r=s.executeQuery()){
                while(r.next()){
                    int year=r.getInt(3);String yearLabel=r.wasNull()?"Year not set":"Year "+year;
                    subjectChoices.add(new Choice(r.getInt(1),r.getString(2)+" / "+yearLabel+" / "+r.getString(4)));
                }
            }
            return disambiguate(subjectChoices);
        } else {
            sql="SELECT "+field.lookupKey()+","+field.lookupLabel()+" FROM "+field.lookupTable()+" ORDER BY "+field.lookupLabel()+","+field.lookupKey();
        }
        List<Choice> result=new ArrayList<>();
        try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement(sql);ResultSet r=s.executeQuery()){
            while(r.next()) result.add(new Choice(r.getInt(1),r.getString(2)));
        }
        Map<String,Long> counts=new HashMap<>();
        for(Choice choice:result) counts.merge(choice.label(),1L,Long::sum);
        List<Choice> display=new ArrayList<>();
        for(Choice choice:result) display.add(counts.get(choice.label())>1
                ?new Choice(choice.id(),choice.label()+" (ID "+choice.id()+")"):choice);
        return display;
    }
    public List<Row> list(Entity entity) throws SQLException {
        String visible=entity.fields().stream().filter(f->!f.secret()).map(Field::column).reduce((a,b)->a+","+b).orElse("");
        String sql="SELECT "+entity.key()+(visible.isEmpty()?"":","+visible)+" FROM "+entity.table()+" ORDER BY "+entity.key();
        List<Row> rows=new ArrayList<>();
        try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement(sql);ResultSet r=s.executeQuery()){
            while(r.next()){Map<String,String> values=new LinkedHashMap<>();int col=2;for(Field f:entity.fields())if(!f.secret()){Object v=r.getObject(col++);values.put(f.column(),v==null?"":v.toString());}rows.add(new Row(r.getInt(1),values));}
        }
        return rows;
    }
    public void save(Entity entity,Integer id,Map<String,String> input)throws SQLException{
        checkUnique(entity,id,input);
        List<Field> fields=new ArrayList<>();List<Object> values=new ArrayList<>();
        for(Field f:entity.fields()){
            String value=input.getOrDefault(f.column(),"").trim();
            if("Academic_Year".equals(f.column())&&(!value.matches("[1-4]")))throw new IllegalArgumentException("Choose an academic year from 1 to 4.");
            if(f.secret()){
                if(value.isEmpty()){if(id==null)throw new IllegalArgumentException("Password is required for a new instructor.");continue;}
                fields.add(f);values.add(Passwords.hash(value.toCharArray()));
            }else{
                if(f.isLookup()&&value.isEmpty())throw new IllegalArgumentException("Choose a "+f.label()+" from the list.");
                fields.add(f);values.add(value.isEmpty()?null:(f.numeric()?Integer.valueOf(value):value));
            }
        }
        if(id==null){String names=fields.stream().map(Field::column).reduce((a,b)->a+","+b).orElseThrow();String marks=String.join(",",Collections.nCopies(fields.size(),"?"));try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement("INSERT INTO "+entity.table()+" ("+names+") VALUES ("+marks+")")){bind(s,values);s.executeUpdate();}}
        else{String assignments=fields.stream().map(f->f.column()+"=?").reduce((a,b)->a+","+b).orElseThrow();values.add(id);try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement("UPDATE "+entity.table()+" SET "+assignments+" WHERE "+entity.key()+"=?")){bind(s,values);if(s.executeUpdate()!=1)throw new SQLException("Record not found.");}}
    }
    private void checkUnique(Entity entity,Integer id,Map<String,String> input)throws SQLException{
        UniqueRule rule=UNIQUE_RULES.get(entity.table());
        if(rule==null)return;
        for(String column:rule.columns()){
            if(input.getOrDefault(column,"").trim().isEmpty())
                throw new IllegalArgumentException("Please enter a value for "+column+".");
        }
        if(id!=null&&sameExistingKey(entity,id,rule,input))return;
        String criteria=rule.columns().stream().map(column->rule.textColumns().contains(column)
                ?"UCASE(TRIM("+column+"))=UCASE(?)":column+"=?").reduce((a,b)->a+" AND "+b).orElseThrow();
        String sql="SELECT COUNT(*) FROM "+entity.table()+" WHERE "+criteria+(id==null?"":" AND "+entity.key()+"<>?");
        try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement(sql)){
            int parameter=1;
            for(String column:rule.columns()){
                String value=input.get(column).trim();
                if(rule.textColumns().contains(column))s.setString(parameter++,value);
                else s.setInt(parameter++,Integer.parseInt(value));
            }
            if(id!=null)s.setInt(parameter,id);
            try(ResultSet r=s.executeQuery()){
                if(r.next()&&r.getInt(1)>0)throw new IllegalArgumentException(rule.message());
            }
        }
    }
    private boolean sameExistingKey(Entity entity,int id,UniqueRule rule,Map<String,String> input)throws SQLException{
        String columns=String.join(",",rule.columns());
        try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement("SELECT "+columns+" FROM "+entity.table()+" WHERE "+entity.key()+"=?")){
            s.setInt(1,id);
            try(ResultSet r=s.executeQuery()){
                if(!r.next())return false;
                for(int i=0;i<rule.columns().size();i++){
                    String column=rule.columns().get(i), value=input.getOrDefault(column,"").trim();
                    Object current=r.getObject(i+1);
                    if(current==null)return false;
                    String old=current.toString().trim();
                    if(rule.textColumns().contains(column)){
                        if(!old.equalsIgnoreCase(value))return false;
                    }else if(!old.equals(value))return false;
                }
                return true;
            }
        }
    }
    private static List<Choice> disambiguate(List<Choice> values){
        Map<String,Long> counts=new HashMap<>();for(Choice value:values)counts.merge(value.label(),1L,Long::sum);
        List<Choice> result=new ArrayList<>();for(Choice value:values)result.add(counts.get(value.label())>1?new Choice(value.id(),value.label()+" (ID "+value.id()+")"):value);return result;
    }
    public void delete(Entity entity,int id)throws SQLException{try(Connection c=Db.connect();PreparedStatement s=c.prepareStatement("DELETE FROM "+entity.table()+" WHERE "+entity.key()+"=?")){s.setInt(1,id);s.executeUpdate();}}
    private static void bind(PreparedStatement s,List<Object> values)throws SQLException{for(int i=0;i<values.size();i++){Object v=values.get(i);if(v==null)s.setNull(i+1,Types.NULL);else s.setObject(i+1,v);}}
}
