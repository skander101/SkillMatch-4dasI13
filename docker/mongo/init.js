// Bases MongoDB par service SkillMatch (collections créées à la première écriture)
const databases = ['messagerie_db', 'commun_notifications', 'tests_db'];
for (const name of databases) {
  const conn = db.getSiblingDB(name);
  conn.createCollection('initialisation');
  conn.initialisation.drop();
}
