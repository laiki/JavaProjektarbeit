import de.tierschutzvereinpangea.dogvision.DogBreedException;
import de.tierschutzvereinpangea.dogvision.backend.DogBreedImplSQLite;

import java.io.File;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class SQLiteTest {

    public static void main(String[] args) {

        final String[] dbStructureCreationCommands = {
            """
                PRAGMA foreign_keys = ON;
            """,
            """
                CREATE TABLE IF NOT EXISTS dog_breed (
                    name TEXT PRIMARY KEY,
                    pictures_root TEXT NOT NULL,
                    thumbnails_root TEXT NOT NULL
                );
            """,
            """
                CREATE TABLE IF NOT EXISTS dog_image (
                    image_id INTEGER PRIMARY KEY,
                    file_path TEXT NOT NULL,
                    is_thumb INTEGER NOT NULL,
                    
                    breed TEXT NOT NULL,
                    FOREIGN KEY(breed) REFERENCES dog_breed(name)
                );
            """};

        File dbFile = new File("persistence/DogBreeds_test.db");
        try {
            if(dbFile.exists()){
                dbFile.delete();
            }
            if (!dbFile.getParentFile().isDirectory() && !dbFile.getParentFile().mkdirs()) {
                throw new IllegalStateException("Cannot create " + dbFile.getParent());
            }
            try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile.toString());
                 Statement stmt = conn.createStatement()) {
                for (String cmd : dbStructureCreationCommands) {
                    try {
                        stmt.execute(cmd);
                    }catch(SQLException except){
                        System.err.println(cmd + " failed");
                        throw except;
                    }
                }
            }
            System.out.println("SQLite-Datenbank bereit: " + dbFile.getAbsolutePath());
        }catch(SQLException excpt){
            excpt.printStackTrace();
        }

        //** nun noch mal mit dem DAO
        try{
            dbFile.delete();
            DogBreedImplSQLite dao = new DogBreedImplSQLite(
                    Path.of("C:\\Users\\alfa\\Desktop\\BreedImages\\_dev"),
                    dbFile.toString()
            );

        }catch(DogBreedException except){
            throw new DogBreedException(except.getMessage());
        }
        //** DB sollte angelegt und gefüllt sein.
    }
}
