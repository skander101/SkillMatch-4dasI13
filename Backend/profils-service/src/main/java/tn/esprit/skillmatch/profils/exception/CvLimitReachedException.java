package tn.esprit.skillmatch.profils.exception;

public class CvLimitReachedException extends RuntimeException {

    public static final String CODE = "cv-limit-reached";
    public static final String TITLE = "Limite de 3 CV atteinte";

    public CvLimitReachedException() {
        super(TITLE);
    }
}
