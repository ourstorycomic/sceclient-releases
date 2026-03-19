package me.ethan.sceclient.database;

import com.google.common.collect.*;
import me.ethan.sceclient.*;
import java.util.*;
import java.sql.*;

public class Database
{
    public static final Database INSTANCE;
    protected final List<Connection> activeConnections;
    
    public Database() {
        this.activeConnections = Lists.newArrayList();
    }
    
    public Connection initConnection() {
        // MySQL connection disabled. Moving to Supabase.
        Client.info("MySQL Database connection disabled.");
        return null;
    }
    
    public void close() {
        this.activeConnections.clear();
        Client.info("MySQL connections cleared.");
    }
    
    static {
        INSTANCE = new Database();
    }
    
    public static class Connection
    {
        public final java.sql.Connection connection;
        
        public Connection(final java.sql.Connection connection) {
            this.connection = connection;
            Database.INSTANCE.activeConnections.add(this);
        }
        
        public PreparedStatement prepareStatement(final String statement) throws SQLException {
            return this.connection.prepareStatement(statement);
        }
    }
}
