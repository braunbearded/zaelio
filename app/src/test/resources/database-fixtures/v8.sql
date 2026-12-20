-- Exact schema from TrackingDatabase.onCreate at da2bd09 (schema v8).
CREATE TABLE trackers(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,description TEXT,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,overviewOrder INTEGER NOT NULL DEFAULT 0);
CREATE TABLE fields(id INTEGER PRIMARY KEY AUTOINCREMENT,trackerId INTEGER NOT NULL,fieldKey TEXT NOT NULL,label TEXT NOT NULL,type TEXT NOT NULL,sortOrder INTEGER NOT NULL,defaultValue TEXT,incrementValue REAL,required INTEGER NOT NULL,prefillFromPrevious INTEGER NOT NULL,FOREIGN KEY(trackerId) REFERENCES trackers(id) ON DELETE CASCADE);
CREATE TABLE sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,trackerId INTEGER NOT NULL,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,overviewOrder INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(trackerId) REFERENCES trackers(id));
CREATE TABLE field_records(id INTEGER PRIMARY KEY AUTOINCREMENT,sessionId INTEGER NOT NULL,trackerId INTEGER NOT NULL,fieldId INTEGER NOT NULL,fieldKey TEXT NOT NULL,valuesJson TEXT NOT NULL,createdAt INTEGER NOT NULL,updatedAt INTEGER NOT NULL,UNIQUE(sessionId,fieldId),FOREIGN KEY(sessionId) REFERENCES sessions(id),FOREIGN KEY(fieldId) REFERENCES fields(id));
INSERT INTO trackers VALUES(11,'Eigener Tracker','Beschreibung',100,200,7);
INSERT INTO trackers VALUES(22,'Leere Vorlage',NULL,300,400,-2);
INSERT INTO trackers VALUES(90,'Gelöscht','',1,2,9);
DELETE FROM trackers WHERE id=90;
INSERT INTO fields VALUES(31,11,'count','Anzahl','int',2,'8',1,1,1);
INSERT INTO fields VALUES(33,11,'weight','Gewicht','float',0,NULL,2.5,0,0);
INSERT INTO sessions VALUES(41,11,500,600,8);
INSERT INTO sessions VALUES(42,11,700,800,-1);
INSERT INTO field_records VALUES(51,41,11,31,'count','{"count":42}',900,1000);
INSERT INTO field_records VALUES(52,42,11,33,'weight','{"weight":null}',1100,1200);
PRAGMA user_version=8;
