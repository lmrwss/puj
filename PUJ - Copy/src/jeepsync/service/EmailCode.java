package jeepsync.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Emails a code to an address and checks the code typed back, through
 * Supabase Auth (the same as the website's js/email-code.js).
 * Create Account, and a new email on the Profile page, are only saved
 * after the right code, so the address is known to be real and the
 * person's own. Supabase only sends and checks the codes: the accounts
 * themselves stay in this app's database.
 *
 * Uses HttpURLConnection (Java's newer HttpClient can't start on some
 * Windows computers). send() and check() wait for the answer, so call
 * them away from the Swing thread.
 */
public class EmailCode {

    /**
     * The Supabase project's Project URL and publishable (anon) key.
     * Both are public; never put the secret (service_role) key here.
     * While they are empty, no code is asked for.
     */
    public static final String PROJECT_URL = "https://kqlvjcxuxaygjfagerbi.supabase.co";
    public static final String PUBLISHABLE_KEY = "sb_publishable_iAM4U_KqqzeV-JSE3UPOeg_GBEG4Gbl";

    /** Supabase allows one code a minute per address. */
    public static final int RESEND_SECONDS = 60;

    /** Gives up on an answer after 15 seconds. */
    private static final int WAIT_MS = 15_000;

    /** Possible answers from the email-code service. */
    public enum Answer {
        SENT,       // the code is on its way
        WAIT,       // a code was sent a moment ago; getSeconds() until another may be sent
        BUSY,       // too many codes this hour
        REFUSED,    // a code can't be sent to this address
        RIGHT,      // the code is right
        WRONG,      // wrong or expired
        TRIES,      // too many tries
        OFFLINE,
        SLOW,
        SETUP,      // the Project URL or key is wrong, or the project refuses
        ERROR,
        OFF         // no Project URL and key yet
    }

    /** What Supabase answered. */
    public static final class Result {

        private final Answer answer;
        private final int seconds;
        private final String detail;

        /** A result with no wait time or detail. */
        public Result(Answer answer) {
            this(answer, 0, "");
        }

        /** A result with a wait time and a detail. */
        public Result(Answer answer, int seconds, String detail) {
            this.answer = answer;
            this.seconds = seconds;
            this.detail = detail == null ? "" : detail;
        }

        /** The service's answer. */
        public Answer getAnswer() {
            return answer;
        }

        /** Seconds to wait before trying again. */
        public int getSeconds() {
            return seconds;
        }

        /** Extra text from the service. */
        public String getDetail() {
            return detail;
        }

        /** What to tell the person (same words as the website). */
        public String problem() {

            String more = detail.isEmpty() ? "" : " (" + detail + ")";

            switch (answer) {
                case OFFLINE:
                    return "Couldn't reach the email service. Check your internet connection and try again.";
                case SLOW:
                    return "The email service took too long to answer. Try again.";
                case WAIT:
                    return "A code was sent a moment ago. You can ask for a new one in " + seconds + " seconds.";
                case BUSY:
                    return "Too many codes were sent in the last hour. Please try again later.";
                case REFUSED:
                    return "A code can't be sent to this address. Check it, or use a different email.";
                case WRONG:
                    return "That code is wrong or has expired. Check it, or press Resend code for a new one.";
                case TRIES:
                    return "Too many tries. Wait a minute, then try again.";
                case SETUP:
                    return "Email codes aren't set up correctly on this app" + more + ".";
                case OFF:
                    return "Email codes aren't set up on this app yet.";
                default:
                    return "Something went wrong" + more + ". Please try again.";
            }
        }

        /** Short text of the result, for checking. */
        @Override
        public String toString() {
            return answer + (seconds > 0 ? " " + seconds + "s" : "") + (detail.isEmpty() ? "" : " (" + detail + ")");
        }
    }

    private final String projectUrl;
    private final String key;

    /** when a code was last sent to each address */
    private final Map<String, Long> sentAt = new ConcurrentHashMap<>();

    /** The project set in PROJECT_URL and PUBLISHABLE_KEY. */
    public EmailCode() {
        this(PROJECT_URL, PUBLISHABLE_KEY);
    }

    /** Another project (the tests use a pretend one on this computer). */
    public EmailCode(String projectUrl, String key) {
        this.projectUrl = projectUrl == null ? "" : projectUrl.trim().replaceAll("/+$", "");
        this.key = key == null ? "" : key.trim();
    }

    /** True when the project URL and key are filled in. */
    public boolean isSetUp() {
        return !projectUrl.isEmpty() && !key.isEmpty();
    }

    /** Seconds until another code may be sent to this address (0: now). */
    public int secondsUntilResend(String email) {

        Long at = sentAt.get(email.trim().toLowerCase());

        if (at == null) {
            return 0;
        }

        long left = RESEND_SECONDS - (System.currentTimeMillis() - at) / 1000;

        return (int) Math.max(0, left);
    }

    // ======================================================
    //  SEND AND CHECK
    // ======================================================

    /** Emails a code to the address (a new address is added to the project's list). */
    public Result send(String email) {

        if (!isSetUp()) {
            return new Result(Answer.OFF);
        }

        String mail = email.trim();
        Reply reply = post("otp", "{\"email\":" + json(mail) + ",\"create_user\":true}");

        if (reply.isOk()) {
            sentAt.put(mail.toLowerCase(), System.currentTimeMillis());
            return new Result(Answer.SENT);
        }

        Result common = commonAnswer(reply);

        if (common != null) {
            return common;
        }

        String text = reply.text();
        String code = reply.field("error_code");

        if (reply.status == 429 || code.contains("rate_limit")) {

            // "you can only request this after 54 seconds"
            Matcher seconds = Pattern.compile("(\\d+)\\s*sec", Pattern.CASE_INSENSITIVE).matcher(text);

            return seconds.find()
                    ? new Result(Answer.WAIT, Integer.parseInt(seconds.group(1)), "")
                    : new Result(Answer.BUSY);
        }

        if (code.equals("email_address_invalid") || code.equals("validation_failed")
                || text.toLowerCase().matches(".*email address .* invalid.*")) {
            return new Result(Answer.REFUSED, 0, text);
        }

        if (reply.status >= 400 && reply.status < 500) {
            return new Result(Answer.SETUP, 0, text.isEmpty() ? "HTTP " + reply.status : text);
        }

        return new Result(Answer.ERROR, 0, text.isEmpty() ? "HTTP " + reply.status : text);
    }

    /** Checks a typed code ("email" covers a new address and one already known). */
    public Result check(String email, String code) {

        if (!isSetUp()) {
            return new Result(Answer.OFF);
        }

        String digits = code.replaceAll("\\D", "");
        Reply reply = post("verify", "{\"type\":\"email\",\"email\":" + json(email.trim())
                + ",\"token\":" + json(digits) + "}");

        if (reply.isOk()) {
            return new Result(Answer.RIGHT);
        }

        Result common = commonAnswer(reply);

        if (common != null) {
            return common;
        }

        if (reply.status == 429) {
            return new Result(Answer.TRIES);
        }

        if (reply.status >= 400 && reply.status < 500) {
            return new Result(Answer.WRONG);
        }

        String text = reply.text();

        return new Result(Answer.ERROR, 0, text.isEmpty() ? "HTTP " + reply.status : text);
    }

    /** The answers that mean the same for sending and checking, or null. */
    private static Result commonAnswer(Reply reply) {

        if (reply.failure != null) {
            return reply.failure;
        }

        String text = reply.text();

        // a wrong Project URL, or a key the project doesn't know ("Invalid API key")
        if (reply.status == 404 || reply.status == 401) {
            return new Result(Answer.SETUP, 0, text.isEmpty() ? "HTTP " + reply.status : text);
        }

        return null;
    }

    // ======================================================
    //  TALKING TO SUPABASE
    // ======================================================

    /** One answer from Supabase: its HTTP status and body, or why there was none. */
    private static final class Reply {

        int status;
        String body = "";
        Result failure;    // no answer (offline, too slow, bad link)

        boolean isOk() {
            return failure == null && status >= 200 && status < 300;
        }

        /** Supabase's own words about what went wrong. */
        String text() {

            for (String name : new String[] { "msg", "message", "error_description", "error" }) {

                String value = field(name);

                if (!value.isEmpty()) {
                    return value;
                }
            }

            return "";
        }

        /** A text field of the JSON body ("" if missing). */
        String field(String name) {

            Matcher m = Pattern.compile("\"" + Pattern.quote(name) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
                    .matcher(body);

            return m.find() ? unescape(m.group(1)).trim() : "";
        }
    }

    /** Sends JSON to the email service and reads its reply. */
    private Reply post(String path, String jsonBody) {

        Reply reply = new Reply();
        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection) new URL(projectUrl + "/auth/v1/" + path).openConnection();

            connection.setRequestMethod("POST");
            connection.setConnectTimeout(WAIT_MS);
            connection.setReadTimeout(WAIT_MS);
            connection.setUseCaches(false);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("apikey", key);

            // the older anon keys are also sent this way; the new sb_ keys are not
            if (!key.startsWith("sb_")) {
                connection.setRequestProperty("Authorization", "Bearer " + key);
            }

            // not sent in streaming mode: then a 401 answer's body couldn't be read
            byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);

            try (OutputStream out = connection.getOutputStream()) {
                out.write(bytes);
            }

            reply.status = connection.getResponseCode();

            InputStream in = reply.status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            reply.body = readAll(in);

        } catch (SocketTimeoutException e) {

            reply.failure = new Result(Answer.SLOW);

        } catch (MalformedURLException | IllegalArgumentException | ClassCastException e) {

            reply.failure = new Result(Answer.SETUP, 0, "the Project URL isn't a web address");

        } catch (IOException e) {

            // no internet, the name can't be looked up, nothing answers...
            reply.failure = new Result(Answer.OFFLINE);

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }

        return reply;
    }

    /** Reads a whole reply as text. */
    private static String readAll(InputStream in) throws IOException {

        if (in == null) {
            return "";
        }

        try (InputStream stream = in) {

            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;

            while ((count = stream.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }

            return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /** A JSON string: quotes, backslashes and control characters escaped. */
    static String json(String text) {

        StringBuilder out = new StringBuilder("\"");

        for (char c : text.toCharArray()) {

            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 0x20) {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }

        return out.append('"').toString();
    }

    /** Turns JSON escapes such as \" back into plain text. */
    private static String unescape(String text) {

        StringBuilder out = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {

            char c = text.charAt(i);

            if (c != '\\' || i + 1 >= text.length()) {
                out.append(c);
                continue;
            }

            char next = text.charAt(++i);

            if (next == 'u' && i + 4 < text.length()) {
                try {
                    out.append((char) Integer.parseInt(text.substring(i + 1, i + 5), 16));
                    i += 4;
                    continue;
                } catch (NumberFormatException e) {
                    // not a \\u escape: kept as it is
                }
            }

            switch (next) {
                case 'n': out.append('\n'); break;
                case 't': out.append('\t'); break;
                case 'r': out.append('\r'); break;
                default:  out.append(next);
            }
        }

        return out.toString();
    }
}
