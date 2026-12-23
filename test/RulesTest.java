import com.callgate.app.Rules;
import com.callgate.app.Rules.Verdict;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class RulesTest {
    static int run, failed;
    static void eq(String what, Object want, Object got) {
        run++;
        if (want == null ? got != null : !want.equals(got)) { failed++; System.out.println("FAIL " + what + ": want " + want + ", got " + got); }
    }
    static Verdict v(String n, boolean contact, List<String> codes) { return Rules.decide(true, true, n, contact, codes); }
    public static void main(String[] a) {
        List<String> la = Arrays.asList("312"), none = Collections.emptyList();
        for (String n : new String[] {"+13125551234", "13125551234", "3125551234", "(312) 555-1234", "+1 312-555-1234", "+13125551234@ims.example"})
            eq("allowed code " + n, Verdict.AREA_CODE, v(n, false, la));
        eq("other area code", Verdict.UNKNOWN, v("+16465551234", false, la));
        eq("code switched off", Verdict.UNKNOWN, v("+13125551234", false, none));
        eq("312 not in area-code position", Verdict.UNKNOWN, v("+16463121234", false, la));
        eq("Netherlands +312", Verdict.UNKNOWN, v("+31255512345", false, la));
        eq("Netherlands, 10 digits after +", Verdict.UNKNOWN, v("+3125551234", false, la));
        eq("7 digits", Verdict.UNKNOWN, v("3125551", false, la));
        eq("short code", Verdict.UNKNOWN, v("31255", false, la));
        eq("toll free", Verdict.UNKNOWN, v("+18005551234", false, la));
        eq("contact from other code", Verdict.CONTACT, v("+12125551234", true, la));
        eq("foreign contact", Verdict.CONTACT, v("+442071234567", true, none));
        for (String n : new String[] {null, "", "+", "anonymous"}) eq("hidden " + n, Verdict.HIDDEN, v(n, false, la));
        eq("off", Verdict.OFF, Rules.decide(false, true, "+12125551234", false, la));
        eq("off, hidden", Verdict.OFF, Rules.decide(false, true, "", false, la));
        eq("no contacts access", Verdict.NOT_READY, Rules.decide(true, false, "+12125551234", false, la));
        for (Verdict x : Verdict.values()) eq("rings " + x, x != Verdict.HIDDEN && x != Verdict.UNKNOWN, x.rings);
        eq("valid 312", true, Rules.isValidAreaCode("312"));
        for (String c : new String[] {"118", "018", "31", "3125", "", null}) eq("invalid " + c, false, Rules.isValidAreaCode(c));
        System.out.println(run + " checks, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
