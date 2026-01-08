# Infinispan does not write to infinispan jdbc store #

* Create an empty database in your favorite database
* Create a database user with password and create the rights to edit schema
* Create two run configuration and set the following system properties:
  * hostName (your IP-Address)
  * databaseName (Name of your schema)
  * databaseUser
  * databasePassword
  * databaseType (e.g. mariadb)
  * driverClassName (e.g. "org.mariadb.jdbc.Driver")
* Change your ip-address in file my-default-jgroups-tcp.xml line 3 and 17
* Then start the two start configurations quickly one after the other.

If you see messages like this:
ATTENTION: Message with id e1a27a09-4f8e-4a47-8858-c7284e21927a does not exist in the database!!!
in the console, the id was not written to the database.

Workaround: Set transactional store to false.