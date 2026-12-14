package uk.gov.companieshouse.overseasentitiesapi.utils;

import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;

import org.apache.commons.lang3.tuple.Pair;
import uk.gov.companieshouse.api.model.beneficialowner.PrivateBoDataApi;
import uk.gov.companieshouse.api.model.beneficialowner.PrivateBoDataListApi;
import uk.gov.companieshouse.api.model.company.CompanyProfileApi;
import uk.gov.companieshouse.api.model.managingofficerdata.ManagingOfficerDataApi;
import uk.gov.companieshouse.api.model.managingofficerdata.ManagingOfficerListDataApi;
import uk.gov.companieshouse.api.model.officers.CompanyOfficerApi;
import uk.gov.companieshouse.api.model.officers.OfficersApi;
import uk.gov.companieshouse.api.model.psc.PscApi;
import uk.gov.companieshouse.api.model.psc.PscsApi;
import uk.gov.companieshouse.api.model.update.OverseasEntityDataApi;
import uk.gov.companieshouse.overseasentitiesapi.exception.ServiceException;
import uk.gov.companieshouse.overseasentitiesapi.service.PrivateDataRetrievalService;
import uk.gov.companieshouse.overseasentitiesapi.service.PublicDataRetrievalService;

public class PublicPrivateDataCombiner {

    private final PublicDataRetrievalService publicDataRetrievalService;
    private final PrivateDataRetrievalService privateDataRetrievalService;
    private final HashHelper hashHelper;

    private Map<String, Pair<PscApi, PrivateBoDataApi>> combinedBOs;
    private Map<String, Pair<CompanyOfficerApi, ManagingOfficerDataApi>> combinedMOs;

    public PublicPrivateDataCombiner(final PublicDataRetrievalService publicDataRetrievalService,
                                     final PrivateDataRetrievalService privateDataRetrievalService, final String salt) {
        this.privateDataRetrievalService = privateDataRetrievalService;
        this.publicDataRetrievalService = publicDataRetrievalService;

        this.hashHelper = new HashHelper(salt);
    }

    /**
     * Returns an instance of Pair containing the public data on the right and private data on the
     * left
     *
     * @return Pair of the public data on the right and private data on the left
     */
    public Pair<CompanyProfileApi, OverseasEntityDataApi> buildMergedOverseasEntityDataPair(String companyNumber, String passThroughTokenHeader) throws ServiceException {
        var publicOE = publicDataRetrievalService.getCompanyProfile(companyNumber, passThroughTokenHeader);
        var privateOE = privateDataRetrievalService.getOverseasEntityData(companyNumber);

        return Pair.of(publicOE, privateOE);
    }

    /**
     * Creates a map of the combined Beneficial Owner data from the public and private APIs <br> Here
     * the Hashed ID is the key, and the value is a Pair of the public data on the left and the
     * private data on the right
     *
     * @return Map of the combined Beneficial Owner data
     * @throws ServiceException
     */
    public Map<String, Pair<PscApi, PrivateBoDataApi>> buildMergedBeneficialOwnerDataMap(String companyNumber, String passThroughTokenHeader)
            throws ServiceException {

        this.combinedBOs = new HashMap<>();

        var privateBOs = privateDataRetrievalService.getBeneficialOwnersData(companyNumber);
        var publicPSCs = publicDataRetrievalService.getPSCs(companyNumber, passThroughTokenHeader);

        if (privateBOs != null && publicPSCs != null) {
            putPrivateBoData(privateBOs);
            putPublicBoData(publicPSCs);
        }

        return combinedBOs;
    }

    /**
     * Creates a map of the combined Managing Officer data from the public and private APIs <br> Here
     * the Hashed ID is the key, and the value is a Pair of the public data on the left and the
     * private data on the right
     *
     * @return Map of the combined Beneficial Owner data
     * @throws ServiceException
     */
    public Map<String, Pair<CompanyOfficerApi, ManagingOfficerDataApi>> buildMergedManagingOfficerDataMap(String companyNumber, String passThroughTokenHeader)
            throws ServiceException {
        this.combinedMOs = new HashMap<>();

        var privateMOs = privateDataRetrievalService.getManagingOfficerData(companyNumber);
        var publicOfficers = publicDataRetrievalService.getOfficers(companyNumber, passThroughTokenHeader);

        if (privateMOs != null && publicOfficers != null) {
            putPrivateMoData(privateMOs);
            putPublicMoData(publicOfficers);
        }

        return combinedMOs;
    }

    private String retrieveHashedId(String officerId) throws ServiceException {
        String hashedId;
        try {
            hashedId = hashHelper.encode(officerId);
        } catch (NoSuchAlgorithmException e) {
            throw new ServiceException("Error hashing ID", e);
        }
        return hashedId;
    }

    private void putPrivateBoData(PrivateBoDataListApi privateBOs) throws ServiceException {
        for (PrivateBoDataApi privateBO : privateBOs.getBoPrivateData()) {
            String hashedId = retrieveHashedId(privateBO.getPscId());

            var pairFromMap = combinedBOs.get(hashedId);
            Pair<PscApi, PrivateBoDataApi> pairToPutInMap;

            if (pairFromMap != null) {
                pairToPutInMap = Pair.of(pairFromMap.getLeft(), privateBO);
            } else {
                pairToPutInMap = Pair.of(null, privateBO);
            }
            combinedBOs.put(hashedId, pairToPutInMap);
        }
    }

    private void putPublicBoData(PscsApi publicPSCs) {
        if (publicPSCs.getItems() != null) {
            for (PscApi publicPSC : publicPSCs.getItems()) {
                String[] linkAsArray = publicPSC
                        .getLinks()
                        .getSelf()
                        .split("/");
                String hashedId = linkAsArray[linkAsArray.length - 1];

                var pairFromMap = combinedBOs.get(hashedId);
                Pair<PscApi, PrivateBoDataApi> pairToGoInMap;

                if (pairFromMap != null) {
                    pairToGoInMap = Pair.of(publicPSC, pairFromMap.getRight());
                } else {
                    pairToGoInMap = Pair.of(publicPSC, null);
                }
                combinedBOs.put(hashedId, pairToGoInMap);
            }
        }
    }

    private void putPrivateMoData(ManagingOfficerListDataApi privateMOs) throws ServiceException {
        if (privateMOs.getManagingOfficerData() != null) {
            for (ManagingOfficerDataApi privateMO : privateMOs.getManagingOfficerData()) {
                String hashedId = retrieveHashedId(privateMO.getManagingOfficerAppointmentId());

                var pairFromMap = combinedMOs.get(hashedId);
                Pair<CompanyOfficerApi, ManagingOfficerDataApi> pairToPutInMap;

                if (pairFromMap != null) {
                    pairToPutInMap = Pair.of(pairFromMap.getLeft(), privateMO);
                } else {
                    pairToPutInMap = Pair.of(null, privateMO);
                }

                combinedMOs.put(hashedId, pairToPutInMap);
            }
        }
    }

    private void putPublicMoData(OfficersApi publicOfficers) {
        if (publicOfficers.getItems() != null) {
            for (CompanyOfficerApi publicOfficer : publicOfficers.getItems()) {
                String[] linkAsArray = publicOfficer.getLinks().getSelf().split("/");
                String hashedId = linkAsArray[linkAsArray.length - 1];

                var pairFromMap = combinedMOs.get(hashedId);
                Pair<CompanyOfficerApi, ManagingOfficerDataApi> pairToPutInMap;

                if (pairFromMap != null) {
                    var pair = combinedMOs.get(hashedId);
                    pairToPutInMap = Pair.of(publicOfficer, pair.getRight());
                } else {
                    pairToPutInMap = Pair.of(publicOfficer, null);
                }
                combinedMOs.put(hashedId, pairToPutInMap);
            }
        }
    }
}
