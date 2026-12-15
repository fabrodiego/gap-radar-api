package db.migration;

import dev.gutubir.radar.vaga.SegmentoClassifier;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Cria a coluna {@code segmento} e classifica as vagas que já existem. */
public class V2__segmento extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        var conn = context.getConnection();
        try (Statement st = conn.createStatement()) {
            st.execute("ALTER TABLE vaga ADD COLUMN segmento TEXT");
            st.execute("CREATE INDEX idx_vaga_segmento ON vaga (segmento)");
        }
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT id, titulo, descricao FROM vaga");
                PreparedStatement up = conn.prepareStatement("UPDATE vaga SET segmento=? WHERE id=?")) {
            while (rs.next()) {
                up.setString(1, SegmentoClassifier.classificar(rs.getString("titulo"), rs.getString("descricao")).name());
                up.setString(2, rs.getString("id"));
                up.addBatch();
            }
            up.executeBatch();
        }
    }
}
