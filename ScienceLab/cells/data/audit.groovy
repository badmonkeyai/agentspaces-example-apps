import groovy.sql.Sql
// DuckDB is already bundled with the console. The connection belongs to this cell.
def connection = java.sql.DriverManager.getConnection('jdbc:duckdb:')
def sql = new Sql(connection)
try {
    sql.execute('create table readings (hour integer, temperature double, energy double, quality varchar)')
    readings.each { r -> sql.executeUpdate('insert into readings values (?, ?, ?, ?)',
        [r.hour(), r.temperature(), r.energy(), r.quality()]) }
    audit = sql.rows('select quality, count(*) as n, min(temperature) as min_temp, max(temperature) as max_temp from readings group by quality order by quality')
        .collect { row -> row.collectEntries { k, v -> [(k.toString()): v] } }
} finally { sql.close() }
audit
