package backend;

import java.io.*;
import java.net.Socket;

/** Client du protocole du serveur : utilisé par l'écran de connexion et par les scénarios de test. */
public class ClientFactures implements Closeable {
    public static class Reponse { public boolean ok; public String message; public byte[] donnees;
        public String texte() { return new String(donnees, java.nio.charset.StandardCharsets.UTF_8); } }
    final Socket s; final DataInputStream in; final DataOutputStream out;

    public ClientFactures(String hote, int port) throws IOException {
        s = new Socket(hote, port); in = new DataInputStream(s.getInputStream()); out = new DataOutputStream(s.getOutputStream());
    }
    public synchronized Reponse appeler(String cmd, String... args) throws IOException {
        out.writeUTF(cmd); out.writeInt(args.length); for (String a : args) out.writeUTF(a); out.flush();
        Reponse r = new Reponse(); r.ok = in.readByte() == 1; r.message = in.readUTF(); r.donnees = new byte[in.readInt()]; in.readFully(r.donnees); return r;
    }
    public void close() throws IOException { try { appeler("DECONNEXION"); } catch (IOException e) { } s.close(); }
}
