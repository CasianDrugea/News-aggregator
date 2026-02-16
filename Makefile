build:
	mvn -q package

run:
	java -Xmx3G -cp target/classes:target/dependency/* Tema1 $(ARGS)

clean:
	mvn -q clean