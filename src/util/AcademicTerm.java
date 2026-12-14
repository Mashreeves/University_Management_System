package util;

/**
 * The academic term used by the Swing app.
 *
 * <p>The original screens have no term selector, so one term is used for every
 * enrollment, teaching assignment and result entry.  Change the two constants
 * (or pass -Dapp.academicYear / -Dapp.semester) when the university moves to a
 * new term.  The database still stores the term on every row, so historic data
 * is not overwritten.</p>
 */
public final class AcademicTerm {

    public static final String YEAR =
            System.getProperty("app.academicYear", "2026/2027");
    public static final String SEMESTER =
            System.getProperty("app.semester", "1");

    private AcademicTerm() {
    }
}
