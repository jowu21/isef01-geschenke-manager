// KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
package geschenkemanager.gift;

import geschenkemanager.gift.GiftList.PersonEntries;
import geschenkemanager.person.Person;
import geschenkemanager.person.PersonService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stellt die Gesamtliste zusammen (E11.1). Sie ist nur eine andere Sicht auf vorhandene Daten: die Personen aus
 * {@link PersonService#list} (dort sortiert) und die Einträge aus {@link GiftService#list} (dort sortiert), hier nach
 * Person und Status gruppiert.
 */
@Service
public class GiftListService {

    private final PersonService persons;
    private final GiftService gifts;

    GiftListService(PersonService persons, GiftService gifts) {
        this.persons = persons;
        this.gifts = gifts;
    }

    /** Alle Personen des Kontos, auch solche ohne Einträge, je mit Ideen, Geschenken und vergangenen Geschenken. */
    @Transactional(readOnly = true)
    public GiftList giftList(UUID accountId) {
        List<Gift> all = gifts.list(accountId, null);
        List<PersonEntries> result = new ArrayList<>();
        for (Person person : persons.list(accountId)) {
            List<Gift> ideas = new ArrayList<>();
            List<Gift> inProgressOrReady = new ArrayList<>();
            List<Gift> given = new ArrayList<>();
            for (Gift gift : all) {
                if (!gift.personId().equals(person.id())) {
                    continue;
                }
                switch (gift.status()) {
                    case IDEA -> ideas.add(gift);
                    case IN_PROGRESS, READY -> inProgressOrReady.add(gift);
                    case GIVEN -> given.add(gift);
                }
            }
            result.add(new PersonEntries(
                    person.name(), person.relation(), person.birthday(), ideas, inProgressOrReady, given));
        }
        return new GiftList(result);
    }
}
