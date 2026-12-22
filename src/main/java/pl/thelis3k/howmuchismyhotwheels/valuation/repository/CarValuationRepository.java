package pl.thelis3k.howmuchismyhotwheels.valuation.repository;

import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import pl.thelis3k.howmuchismyhotwheels.valuation.model.CarValuation;
import pl.thelis3k.howmuchismyhotwheels.valuation.model.ValuationSource;

import java.util.List;
import java.util.Optional;

@Repository
public interface CarValuationRepository extends MongoRepository<CarValuation, String> {

    Optional<CarValuation> findFirstByHotWheelsCarIdAndSourceOrderByValuationDateDesc(String hotWheelsCarId, ValuationSource source);

    List<CarValuation> findAllByHotWheelsCarId(String hotWheelsCarId);

    void deleteByHotWheelsCarId(String hotWheelsCarId);

    // Only the newest valuation of each car and source counts. sortDirection: 1 = cheapest, -1 = most expensive.
    @Aggregation(pipeline = {
            "{ '$match': { 'source': { '$in': ['EBAY', 'VINTED', 'OLX'] } } }",
            "{ '$sort': { 'valuationDate': -1 } }",
            "{ '$group': { '_id': { 'car': '$hotWheelsCarId', 'source': '$source' }, 'latest': { '$first': '$$ROOT' } } }",
            "{ '$replaceRoot': { 'newRoot': '$latest' } }",
            "{ '$sort': { 'smartAveragePrice': ?0 } }",
            "{ '$limit': 1 }"
    })
    Optional<CarValuation> findExtremeAmongLatest(int sortDirection);

    @Aggregation(pipeline = {
            "{ '$group': { '_id': '$hotWheelsCarId' } }",
            "{ '$count': 'total' }"
    })
    Long countDistinctValuedCars();
}