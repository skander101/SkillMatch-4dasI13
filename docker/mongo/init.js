// Bases MongoDB par service SkillMatch (collections créées à la première écriture)
const databases = ['messagerie_db', 'notifications_db', 'tests_db'];
for (const name of databases) {
  const db = db.getSiblingDB(name);
  db.createCollection('initialisation');
  db.initialisation.drop();
}
