# Encontra um Java 21 ou mais novo e guarda o caminho em JAVA (usado pelos outros scripts .sh)

# Mostra o número da versão principal de um executável java
versao_java() {
    "$1" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -n 1
}

# Procura no JAVA_HOME, no PATH e no local padrão do macOS
JAVA=""
JAVA_MAC=""
if [ -x /usr/libexec/java_home ]; then
    JAVA_MAC="$(/usr/libexec/java_home -v 21+ 2> /dev/null)/bin/java"
fi
for candidato in "$JAVA_HOME/bin/java" "$(command -v java)" "$JAVA_MAC"; do
    if [ -x "$candidato" ]; then
        versao=$(versao_java "$candidato")
        if [ "${versao:-0}" -ge 21 ]; then
            JAVA="$candidato"
            break
        fi
    fi
done

if [ -z "$JAVA" ]; then
    echo "Java 21 ou mais novo não encontrado. Instale o JDK 21 ou aponte JAVA_HOME para ele."
    exit 1
fi

# O Maven Wrapper precisa usar o mesmo Java (sem JAVA_HOME ele usa o do PATH)
if [ "$JAVA" = "$JAVA_MAC" ]; then
    JAVA_HOME=$(dirname "$(dirname "$JAVA")")
    export JAVA_HOME
elif [ "$JAVA" != "$JAVA_HOME/bin/java" ]; then
    unset JAVA_HOME
fi
