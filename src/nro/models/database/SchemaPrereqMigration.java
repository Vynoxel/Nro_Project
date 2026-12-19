package nro.models.database;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import nro.models.utils.Logger;

/**
 * Chạy trước mọi đợt migration: tạo sẵn bảng / cột mà server chỉ tạo khi chạy (hoặc ở đợt sau), để DB cài mới từ sql/team2026.sql
 * (Termux, bản offline) không làm các đợt migration dừng giữa chừng. Mọi lệnh đều chạy lại được, DB đã đủ thì không đổi gì.
 */
public class SchemaPrereqMigration {

    static final String[] SQL = {
        "create table if not exists season_event_top_closed (top_id int primary key, closed_at timestamp not null default current_timestamp)",
        "create table if not exists season_event_reward_item (id bigint primary key auto_increment, player_id bigint not null,"
        + " top_id int not null, rank_no int not null, item_id int not null, qty int not null, days int not null default 0,"
        + " created_at timestamp not null default current_timestamp, key (player_id))",
        "create table if not exists season_event_kv (k varchar(64) primary key, v varchar(255) not null)",
        "create table if not exists box_perm_pity (player_id bigint not null, box_id int not null, item_id int not null, cnt int not null default 0,"
        + " primary key (player_id, box_id, item_id))",
        "alter table season_event add column if not exists phu tinyint not null default 0, add column if not exists start_at date null,"
        + " add column if not exists end_at date null",
        "alter table item_box_reward add column if not exists pity int not null default 0, add column if not exists perm_pity int not null default 0",
        "alter table item_box_reward modify perm_rate decimal(6,2) not null default 0",};

    public static void run(Connection con) {
        try (Statement st = con.createStatement()) {
            for (String s : SQL) {
                try {
                    st.executeUpdate(s);
                } catch (Exception e) {
                    Logger.error("Chuẩn bị bảng: " + e.getMessage() + "\n");
                }
            }
            int len = 0;
            try (ResultSet rs = st.executeQuery("select character_maximum_length from information_schema.columns where table_schema = database()"
                    + " and table_name = 'item_template' and column_name = 'description'")) {
                if (rs.next()) {
                    len = rs.getInt(1);
                }
            }
            if (len > 0 && len < 77) {
                st.executeUpdate("alter table item_template modify description varchar(77)"); // mô tả gốc dài tới 77 ký tự
            }
        } catch (Exception e) {
            Logger.error("Chuẩn bị bảng: " + e.getMessage() + "\n");
        }
    }
}
